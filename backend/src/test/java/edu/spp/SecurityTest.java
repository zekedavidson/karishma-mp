package edu.spp;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.spp.security.*;
import edu.spp.repository.DbRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SecurityTest {
    private final String secret="test-secret-with-more-than-thirty-two-bytes";
    @Test void completeRoleRouteMatrix(){String[] roles={"ADMIN","FACULTY","STUDENT"};boolean[][] expected={{true,true,false},{false,true,false},{false,false,true}};String[] routes={"/api/admin/users","/api/faculty/offerings","/api/student/overview"};for(int i=0;i<3;i++)for(int j=0;j<3;j++)assertEquals(expected[i][j],AccessPolicy.routeAllowed(roles[i],routes[j]),roles[i]+routes[j]);}
    @Test void revocationAndForcedPasswordChange() throws Exception {var db=mock(DbRepository.class);var tokens=new TokenService(secret);var filter=new AuthFilter(tokens,db,new ObjectMapper());var user=new HashMap<String,Object>(Map.of("id",1L,"role","STUDENT","token_version",0,"active",true,"must_change_password",false));String token=tokens.issue(user);when(db.one("user",1L)).thenReturn(user);
        assertEquals(200,request(filter,token));user.put("token_version",1);assertEquals(401,request(filter,token));user.put("token_version",0);user.put("must_change_password",true);assertEquals(403,request(filter,token));user.put("must_change_password",false);user.put("active",false);assertEquals(401,request(filter,token));}
    private int request(AuthFilter f,String token)throws Exception{var req=new MockHttpServletRequest("GET","/api/student/overview");req.addHeader("Authorization","Bearer "+token);var res=new MockHttpServletResponse();f.doFilter(req,res,new MockFilterChain());return res.getStatus();}
    @Test void facultyCannotReadAnotherOfferingAndStudentMustBeEnrolled(){var db=mock(DbRepository.class);when(db.one("offering",10L)).thenReturn(Map.of("faculty_id",7L,"status","OPEN"));when(db.one("enrolled",10L,9L)).thenReturn(null);var access=new AccessPolicy(db);assertThrows(edu.spp.service.ApiException.class,()->access.offering(new edu.spp.model.Actor(8,"FACULTY"),10,false));assertThrows(edu.spp.service.ApiException.class,()->access.offering(new edu.spp.model.Actor(9,"STUDENT"),10,false));}
}
