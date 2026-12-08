package cn.sias.study.service;

import cn.sias.study.entity.Models.*;
import cn.sias.study.mapper.StudyMapper;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudyService implements CommandLineRunner {
    private final StudyMapper db;
    private final Clock clock;
    private final Map<String,Pass> passes=new ConcurrentHashMap<>();
    public record Pass(String token,long until) {
        boolean validAt(long now) { return now>=until-120000 && now<until; }
    }
    @Value("${study.demo}") private boolean demo;
    @Value("${STUDY_ADMIN_PASSWORD:}") private String adminPassword;
    public StudyService(StudyMapper db,Clock clock) { this.db=db; this.clock=clock; }
    public static void require(boolean ok,int code,String message) {
        if(!ok) throw new ResponseStatusException(HttpStatus.valueOf(code),message);
    }
    @Override @Transactional public void run(String... args) {
        if(db.account("admin")==null) {
            require(demo || adminPassword.length()>=12,400,"首次部署请设置至少 12 位的 STUDY_ADMIN_PASSWORD");
            db.addAccount(new Account("admin",Credentials.hash(adminPassword.isEmpty()?"DeskAdmin2026":adminPassword),"ADMIN"));
            if(demo) db.addAccount(new Account("student01",Credentials.hash("StudyRoom2026"),"STUDENT"));
            for(Room room:db.rooms()) for(int index=1;index<=(room.id().equals("A")?24:12);index++)
                db.addSeat(room.id()+"-"+String.format("%02d",index),room.id());
        }
    }
    public Identity authenticate(String login,String password,boolean register) {
        require(login!=null && login.matches("[A-Za-z0-9_]{3,40}") && password!=null && password.length()<=100,400,"账号须为 3–40 位字母、数字或下划线");
        login=login.toLowerCase(Locale.ROOT);
        if(register) {
            require(password.length()>=8,400,"密码至少 8 位");
            db.addAccount(new Account(login,Credentials.hash(password),"STUDENT"));
        }
        Account account=db.account(login);
        require(account!=null && Credentials.matches(password,account.secret()),401,"账号或密码不正确");
        return new Identity(account.login(),account.role());
    }
    @Scheduled(fixedDelay=10000) @Transactional public void sweep() { long now=clock.millis(); db.expire(now); db.finish(now); }
    @Transactional public void reserve(Identity user,String seat,int minutes) {
        require(user.role().equals("STUDENT"),403,"请使用学生账号预约");
        require(Set.of(30,60,120,180).contains(minutes),400,"自习时长无效");
        sweep(); require(Boolean.TRUE.equals(db.lockSeat(seat)),409,"座位不存在或已停用");
        long now=clock.millis(); db.reserve(seat,user.login(),now,now+900000,now+minutes*60000L);
    }
    public Pass pass(String room) {
        require(db.rooms().stream().anyMatch(item->item.id().equals(room)),404,"空间不存在");
        long now=clock.millis(); return passes.compute(room,(key,old)->old!=null && old.validAt(now)?old:new Pass(UUID.randomUUID().toString(),now+120000));
    }
    @Transactional public void act(Identity user,long id,String action,String token) {
        Booking record=db.booking(id); require(record!=null,404,"预约不存在");
        boolean admin=user.role().equals("ADMIN"); require(admin || record.login().equals(user.login()),403,"只能操作本人的预约");
        long now=clock.millis(); int changed;
        switch(action) {
            case "checkin" -> {
                Pass pass=passes.get(record.room()); require(!admin && pass!=null && pass.validAt(now) && pass.token().equals(token),400,"房间码不匹配或已失效，请重新扫码");
                changed=db.checkIn(id,now);
            }
            case "cancel" -> changed=db.close(id,"RESERVED","CANCELLED",now);
            case "checkout" -> changed=db.close(id,"IN_USE","FINISHED",now);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"操作无效");
        }
        require(changed==1,409,"预约状态已变化或已到期，请刷新");
    }
    @Transactional public void editSeat(String code,String mode) {
        require(db.lockSeat(code)!=null,404,"座位不存在"); sweep();
        require(db.active(code)==0,409,"有进行中的预约，不能更改座位");
        switch(mode) {case "remove" -> db.removeSeat(code); case "open","pause" -> db.enable(code,mode.equals("open")); default -> require(false,400,"操作无效");}
    }
    public Map<String,Object> board(Identity user) {
        sweep(); int missed=db.violations(user.login());
        return Map.of("user",user,"rooms",db.rooms(),"seats",db.seats(),"records",db.records(user.role().equals("ADMIN")?null:user.login()),"missed",missed,"credit",Math.max(0,100-missed*5));
    }
    public void room(String id,String label) {
        require(id!=null && id.matches("[A-Z]{1,4}") && label!=null && !label.isBlank() && label.length()<=60,400,"空间代号限 1–4 位大写字母，名称限 60 字");
        db.addRoom(new Room(id,label.strip()));
    }
    public void seat(String room,String code) {
        require(room!=null && room.matches("[A-Z]{1,4}") && code!=null && code.matches(room+"-[0-9]{2,3}"),400,"座号格式：空间代号-两至三位数字"); db.addSeat(code,room);
    }
}
