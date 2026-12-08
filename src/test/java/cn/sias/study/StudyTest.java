package cn.sias.study;

import cn.sias.study.entity.Models.*;
import cn.sias.study.mapper.StudyMapper;
import cn.sias.study.service.StudyService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import java.time.Clock;
import java.util.concurrent.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@AutoConfigureMockMvc
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:study;MODE=MySQL;DATABASE_TO_LOWER=TRUE","study.demo=true"})
class StudyTest {
    @Autowired StudyService service; @Autowired StudyMapper db; @Autowired JdbcTemplate jdbc; @Autowired MockMvc mvc;
    @MockBean Clock clock;
    final long start=1800000000000L;
    final Identity student=new Identity("student01","STUDENT");
    @BeforeEach void reset(){jdbc.update("DELETE FROM booking");when(clock.millis()).thenReturn(start);}
    Booking reserve(){service.reserve(student,"A-23",120);return db.records(student.login()).get(0);}
    @Test void cancelAndReuse(){Booking first=reserve();service.act(student,first.id(),"cancel",null);assertEquals("CANCELLED",db.booking(first.id()).state());assertTrue(reserve().id()>first.id());}
    @Test void checkinAndCheckout(){Booking record=reserve();service.act(student,record.id(),"checkin",service.pass("A").token());assertEquals("IN_USE",db.booking(record.id()).state());service.act(student,record.id(),"checkout",null);assertEquals(0,db.active("A-23"));}
    @Test void wrongRoomAndExpiredCode(){Booking record=reserve();assertThrows(ResponseStatusException.class,()->service.act(student,record.id(),"checkin",service.pass("B").token()));String token=service.pass("A").token();when(clock.millis()).thenReturn(start+120000);assertThrows(ResponseStatusException.class,()->service.act(student,record.id(),"checkin",token));}
    @Test void exactDeadline(){Booking record=reserve();when(clock.millis()).thenReturn(start+899999);service.sweep();assertEquals("RESERVED",db.booking(record.id()).state());when(clock.millis()).thenReturn(start+900000);assertThrows(ResponseStatusException.class,()->service.act(student,record.id(),"checkin",service.pass("A").token()));service.sweep();service.sweep();assertEquals("EXPIRED",db.booking(record.id()).state());assertEquals(95,service.board(student).get("credit"));reserve();}
    @Test void endAtFinish(){Booking record=reserve();service.act(student,record.id(),"checkin",service.pass("A").token());when(clock.millis()).thenReturn(record.finish());service.sweep();assertEquals("FINISHED",db.booking(record.id()).state());assertEquals(0,db.active("A-23"));}
    @Test void oneBookingPerStudent(){reserve();assertThrows(DataIntegrityViolationException.class,()->service.reserve(student,"A-01",60));}
    @Test void concurrency() throws Exception {Identity other=service.authenticate("reader02","testPassword",true);ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch go=new CountDownLatch(1);try{var attempts=java.util.stream.Stream.of(student,other).map(user->pool.submit(()->{go.await();try{service.reserve(user,"A-23",120);return 1;}catch(DataIntegrityViolationException conflict){return 0;}})).toList();go.countDown();assertEquals(1,attempts.get(0).get(10,TimeUnit.SECONDS)+attempts.get(1).get(10,TimeUnit.SECONDS));}finally{pool.shutdownNow();}}
    @Test void seatMaintenance(){service.seat("A","A-99");service.editSeat("A-99","pause");assertThrows(ResponseStatusException.class,()->service.reserve(student,"A-99",60));service.editSeat("A-99","open");service.editSeat("A-99","remove");reserve();assertThrows(ResponseStatusException.class,()->service.editSeat("A-23","pause"));}
    @Test void accessControl() throws Exception {mvc.perform(get("/api/board")).andExpect(status().isUnauthorized());mvc.perform(post("/api/login").contentType("application/json").content("{\"login\":\"student01\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());MockHttpSession session=new MockHttpSession();session.setAttribute("user",student);mvc.perform(get("/api/admin/rooms/A/pass").session(session)).andExpect(status().isForbidden());Booking record=reserve();assertThrows(ResponseStatusException.class,()->service.act(new Identity("other","STUDENT"),record.id(),"cancel",null));}
    @Test void readableRoomQr() throws Exception {MockHttpSession session=new MockHttpSession();session.setAttribute("user",new Identity("admin","ADMIN"));byte[] png=mvc.perform(get("/api/admin/rooms/A/qr").session(session)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();var img=ImageIO.read(new ByteArrayInputStream(png));int width=img.getWidth();var source=new RGBLuminanceSource(width,width,img.getRGB(0,0,width,width,null,0,width));String url=new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();assertTrue(url.endsWith("/#checkin="+service.pass("A").token()));}
}
