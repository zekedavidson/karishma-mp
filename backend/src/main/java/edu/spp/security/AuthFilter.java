package edu.spp.security;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.spp.model.Actor;
import edu.spp.repository.DbRepository;
import edu.spp.service.ApiException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Map;

@Component
public class AuthFilter extends OncePerRequestFilter {
    private final TokenService tokens; private final DbRepository db; private final ObjectMapper json;
    public AuthFilter(TokenService t,DbRepository d,ObjectMapper j) { tokens=t;db=d;json=j; }
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
        res.setHeader("Content-Security-Policy","default-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'self'");
        res.setHeader("X-Content-Type-Options","nosniff"); res.setHeader("Referrer-Policy","no-referrer");
        String path=req.getRequestURI();
        if(path.startsWith("/api/"))res.setHeader("Cache-Control","no-store");
        if(!path.startsWith("/api/")||path.equals("/api/auth/login")) {chain.doFilter(req,res);return;}
        res.setHeader("Cache-Control","no-store");
        try {
            String header=req.getHeader("Authorization");
            if(header==null||!header.startsWith("Bearer ")) throw new ApiException(401,"UNAUTHORIZED","Please sign in");
            var claims=tokens.parse(header.substring(7));
            long id;
            try {id=Long.parseLong(claims.getSubject());} catch(Exception e) {throw new ApiException(401,"UNAUTHORIZED","Please sign in again");}
            var user=db.one("user",id);
            if(user==null||!truth(user.get("active"))||((Number)user.get("token_version")).intValue()!=claims.get("tv",Integer.class)) throw new ApiException(401,"UNAUTHORIZED","Please sign in again");
            String role=user.get("role").toString();
            if(truth(user.get("must_change_password"))&&!path.equals("/api/auth/change-password")&&!path.equals("/api/auth/logout")) throw new ApiException(403,"PASSWORD_CHANGE_REQUIRED","Please change your temporary password");
            if(!AccessPolicy.routeAllowed(role,path)) throw new ApiException(403,"FORBIDDEN","Access denied");
            req.setAttribute("actor",new Actor(id,role)); chain.doFilter(req,res);
        } catch(ApiException e) {res.setStatus(e.status);res.setContentType("application/json");json.writeValue(res.getOutputStream(),Map.of("code",e.code,"message",e.getMessage()));}
    }
    public static boolean truth(Object o) {return Boolean.TRUE.equals(o)||(o instanceof Number n&&n.intValue()!=0);}
}
