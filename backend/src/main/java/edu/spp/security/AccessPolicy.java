package edu.spp.security;
import edu.spp.model.Actor;
import edu.spp.repository.DbRepository;
import edu.spp.service.ApiException;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component
public class AccessPolicy {
    private final DbRepository db;
    public AccessPolicy(DbRepository db) {this.db=db;}
    public static boolean routeAllowed(String role,String path) {
        if(path.startsWith("/api/admin/")) return role.equals("ADMIN");
        if(path.startsWith("/api/faculty/")) return role.equals("ADMIN")||role.equals("FACULTY");
        if(path.startsWith("/api/student/")) return role.equals("STUDENT");
        return true;
    }
    public Map<String,Object> offering(Actor a,long id,boolean edit) {
        var o=db.one("offering",id);
        if(o==null) throw new ApiException(404,"NOT_FOUND","Offering not found");
        boolean allowed=a.admin() || (a.role().equals("FACULTY")&&((Number)o.get("faculty_id")).longValue()==a.id()) || (!edit&&a.role().equals("STUDENT")&&db.one("enrolled",id,a.id())!=null);
        if(!allowed) throw new ApiException(403,"FORBIDDEN","Access denied");
        if(edit&&"FINALIZED".equals(o.get("status"))) throw new ApiException(409,"FINALIZED","This offering is finalized");
        return o;
    }
    public void enrolled(long offering,long student) { if(db.one("enrolled",offering,student)==null) throw new ApiException(400,"NOT_ENROLLED","Student is not enrolled in this offering"); }
}
