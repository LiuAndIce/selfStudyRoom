package cn.sias.study.controller;

import cn.sias.study.entity.Models.Identity;
import cn.sias.study.service.StudyService;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import jakarta.servlet.http.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import static cn.sias.study.service.StudyService.require;

@RestController @RequestMapping("/api")
public class StudyApi {
    private final StudyService service;
    public StudyApi(StudyService service) { this.service=service; }
    public record Login(String login,String password) {}
    public record Reserve(String seat,int minutes) {}
    public record Token(String token) {}
    public record Space(String id,String label) {}
    public record SeatInput(String room,String code) {}
    private Identity user(HttpSession session) {
        Identity user=(Identity)session.getAttribute("user"); require(user!=null,401,"请先登录"); return user;
    }
    private void admin(HttpSession session) { require(user(session).role().equals("ADMIN"),403,"需要管理员权限"); }
    @PostMapping({"/login","/register"}) Identity login(@RequestBody Login input,HttpServletRequest request) {
        Identity identity=service.authenticate(input.login(),input.password(),request.getServletPath().endsWith("/register"));
        HttpSession session=request.getSession(); request.changeSessionId(); session.setAttribute("user",identity); return identity;
    }
    @PostMapping("/logout") void logout(HttpSession session) { session.invalidate(); }
    @GetMapping("/board") Object board(HttpSession session) {return service.board(user(session));}
    @PostMapping("/bookings") void reserve(@RequestBody Reserve input,HttpSession session) {service.reserve(user(session),input.seat(),input.minutes());}
    @PostMapping("/bookings/{id}/{action}") void action(@PathVariable long id,@PathVariable String action,@RequestBody Token input,HttpSession session) {service.act(user(session),id,action,input.token());}
    @PostMapping("/admin/rooms") void room(@RequestBody Space input,HttpSession session) {admin(session); service.room(input.id(),input.label());}
    @PostMapping("/admin/seats") void seat(@RequestBody SeatInput input,HttpSession session) {admin(session); service.seat(input.room(),input.code());}
    @PostMapping("/admin/seats/{code}/{mode}") void change(@PathVariable String code,@PathVariable String mode,@RequestBody Map<String,String> body,HttpSession session) {admin(session);service.editSeat(code,mode);}
    @GetMapping("/admin/rooms/{room}/pass") Object pass(@PathVariable String room,HttpSession session) {admin(session);return service.pass(room);}
    @GetMapping(value="/admin/rooms/{room}/qr",produces="image/png") ResponseEntity<byte[]> qr(@PathVariable String room,HttpSession session) throws Exception {
        admin(session); var pass=service.pass(room);
        String url=ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()+"/#checkin="+pass.token();
        var bits=new QRCodeWriter().encode(url,BarcodeFormat.QR_CODE,300,300);
        BufferedImage image=new BufferedImage(300,300,BufferedImage.TYPE_INT_RGB);
        for(int row=0;row<300;row++) for(int col=0;col<300;col++) image.setRGB(col,row,bits.get(col,row)?0x152d28:0xffffff);
        var out=new ByteArrayOutputStream();ImageIO.write(image,"PNG",out);return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(out.toByteArray());
    }
}
