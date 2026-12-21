package edu.spp.service;
import edu.spp.model.*;
import edu.spp.repository.DbRepository;
import edu.spp.security.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class AuthService {
    private final DbRepository db;private final ActorTransactions tx;private final TokenService tokens;
    private final BCryptPasswordEncoder bcrypt=new BCryptPasswordEncoder(12);
    private final String dummy=bcrypt.encode("unavailable-account-password");
    public AuthService(DbRepository d,ActorTransactions x,TokenService t) {db=d;tx=x;tokens=t;}
    public Map<String,Object> login(Requests.Login r) {
        var u=db.one("userEmail",r.email().trim().toLowerCase(Locale.ROOT));
        boolean match=bcrypt.matches(r.password(),u==null?dummy:u.get("password_hash").toString());
        boolean locked=u!=null&&AuthFilter.truth(u.get("account_locked"));
        if(u==null||!AuthFilter.truth(u.get("active"))||locked||!match) {
            if(u!=null&&!locked) tx.run(new Actor(((Number)u.get("id")).longValue(),u.get("role").toString()),()->{
                db.write("loginFail",u.get("id"));return null;
            });
            throw new ApiException(401,"INVALID_CREDENTIALS","Email or password is incorrect, or sign-in is temporarily unavailable");
        }
        tx.run(new Actor(((Number)u.get("id")).longValue(),u.get("role").toString()),()->{db.write("loginSuccess",u.get("id"));return null;});
        return Map.of("token",tokens.issue(u),"role",u.get("role"),"userId",u.get("id"),"mustChangePassword",AuthFilter.truth(u.get("must_change_password")));
    }
    public void logout(Actor a) {tx.run(a,()->{db.write("bumpToken",a.id());return null;});}
    public void password(Actor a,Requests.Password r) {
        tx.run(a,()->{var u=db.one("user",a.id());if(!bcrypt.matches(r.currentPassword(),u.get("password_hash").toString()))throw new ApiException(400,"INVALID_PASSWORD","Current password is incorrect");db.write("password",bcrypt.encode(r.newPassword()),a.id());return null;});
    }
    public String hash(String s) {return bcrypt.encode(s);}
}
