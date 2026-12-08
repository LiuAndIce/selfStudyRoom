package cn.sias.study.mapper;

import cn.sias.study.entity.Models.*;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface StudyMapper {
    @Select("SELECT login,secret,role FROM account WHERE login=#{login}") Account account(String login);
    @Insert("INSERT INTO account(login,secret,role) VALUES(#{login},#{secret},#{role})") void addAccount(Account account);
    @Select("SELECT id,label FROM room ORDER BY id") List<Room> rooms();
    @Insert("INSERT INTO room(id,label) VALUES(#{id},#{label})") void addRoom(Room room);
    @Select("SELECT COUNT(*) FROM seat WHERE room_id=#{room}") int seatCount(String room);
    @Insert("INSERT INTO seat(code,room_id) VALUES(#{code},#{room})") void addSeat(String code,String room);
    @Select("SELECT enabled FROM seat WHERE code=#{code} FOR UPDATE") Boolean lockSeat(String code);
    @Update("UPDATE seat SET enabled=#{enabled} WHERE code=#{code}") void enable(String code,boolean enabled);
    @Delete("DELETE FROM seat WHERE code=#{code}") int removeSeat(String code);
    @Select("SELECT s.code,s.room_id AS room,CASE WHEN s.enabled=FALSE THEN 'OFFLINE' ELSE COALESCE(b.state,'FREE') END AS state FROM seat s LEFT JOIN booking b ON b.seat=s.code AND b.active=1 ORDER BY s.room_id,s.code") List<Seat> seats();
    @Insert("INSERT INTO booking(seat,login,created,deadline,finish,state,active) VALUES(#{seat},#{login},#{now},#{deadline},#{finish},'RESERVED',1)") void reserve(String seat,String login,long now,long deadline,long finish);
    String RECORDS="SELECT b.id,b.seat,s.room_id AS room,b.login,b.created,b.deadline,b.finish,b.checked,b.closed,b.state FROM booking b JOIN seat s ON s.code=b.seat ";
    @Select("<script>"+RECORDS+"<where><if test='login != null'>b.login=#{login}</if></where> ORDER BY b.id DESC LIMIT 200</script>") List<Booking> records(String login);
    @Select(RECORDS+"WHERE b.id=#{id}") Booking booking(long id);
    @Select("SELECT COUNT(*) FROM booking WHERE seat=#{code} AND active=1") int active(String code);
    @Select("SELECT COUNT(*) FROM booking WHERE login=#{login} AND state='EXPIRED'") int violations(String login);
    @Update("UPDATE booking SET state='IN_USE',checked=#{now} WHERE id=#{id} AND state='RESERVED' AND deadline>#{now}") int checkIn(long id,long now);
    @Update("UPDATE booking SET state=#{state},active=NULL,closed=#{now} WHERE id=#{id} AND state=#{before} AND ((state='RESERVED' AND deadline>#{now}) OR (state='IN_USE' AND finish>#{now}))") int close(long id,String before,String state,long now);
    @Update("UPDATE booking SET state='EXPIRED',closed=deadline,active=NULL WHERE active=1 AND state='RESERVED' AND deadline<=#{now}") int expire(long now);
    @Update("UPDATE booking SET state='FINISHED',closed=finish,active=NULL WHERE active=1 AND state='IN_USE' AND finish<=#{now}") int finish(long now);
}
