package edu.spp;
import edu.spp.service.*;
import edu.spp.model.Requests;
import edu.spp.repository.DbRepository;
import edu.spp.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Map;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class LockoutTest {
    @Test void databaseLockFlagRejectsEvenCorrectPassword(){var db=mock(DbRepository.class);var tx=mock(ActorTransactions.class);var tokens=new TokenService("test-key-with-at-least-thirty-two-bytes");var hash=new BCryptPasswordEncoder(12).encode("CorrectPassword42!");when(db.one("userEmail","locked@spp.local")).thenReturn(Map.of("id",1L,"role","STUDENT","active",true,"account_locked",1,"password_hash",hash));var service=new AuthService(db,tx,tokens);var error=assertThrows(ApiException.class,()->service.login(new Requests.Login("locked@spp.local","CorrectPassword42!")));assertEquals(401,error.status);verifyNoInteractions(tx);}
}
