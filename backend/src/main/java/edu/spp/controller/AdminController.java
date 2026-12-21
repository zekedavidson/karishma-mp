package edu.spp.controller;
import edu.spp.model.*;
import edu.spp.service.*;
import edu.spp.etl.EtlService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Map;
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;private final DashboardService dashboard;private final EtlService etl;private final PredictionService predictions;
    public AdminController(AdminService a,DashboardService d,EtlService e,PredictionService p){admin=a;dashboard=d;etl=e;predictions=p;}
    @GetMapping("/users") public Object users(){return admin.list("users");}
    @PostMapping("/users") public Object user(@RequestAttribute Actor actor,@Valid @RequestBody Requests.User r){return Map.of("id",admin.createUser(actor,r));}
    @PutMapping("/users") public Object update(@RequestAttribute Actor actor,@Valid @RequestBody Requests.User r){admin.updateUser(actor,r);return Map.of("ok",true);}
    @GetMapping("/subjects") public Object subjects(){return admin.list("subjects");}
    @PostMapping("/subjects") public Object subject(@RequestAttribute Actor actor,@Valid @RequestBody Requests.Subject r){return Map.of("id",admin.subject(actor,r));}
    @PostMapping("/subjects/{id}/prerequisites/{prereqId}") public Object edge(@RequestAttribute Actor actor,@PathVariable long id,@PathVariable long prereqId){admin.edge(actor,id,prereqId,true);return Map.of("ok",true);}
    @DeleteMapping("/subjects/{id}/prerequisites/{prereqId}") public Object remove(@RequestAttribute Actor actor,@PathVariable long id,@PathVariable long prereqId){admin.edge(actor,id,prereqId,false);return Map.of("ok",true);}
    @GetMapping("/terms") public Object terms(){return admin.list("terms");}
    @PostMapping("/terms") public Object term(@RequestAttribute Actor actor,@Valid @RequestBody Requests.Term r){return Map.of("id",admin.term(actor,r));}
    @GetMapping("/offerings") public Object offerings(){return admin.list("offerings");}
    @PostMapping("/offerings") public Object offering(@RequestAttribute Actor actor,@Valid @RequestBody Requests.Offering r){return Map.of("id",admin.offering(actor,r));}
    @PostMapping("/offerings/{id}/enrollments") public Object enroll(@RequestAttribute Actor actor,@PathVariable long id,@Valid @RequestBody Requests.Enrollment r){admin.enroll(actor,id,r);return Map.of("ok",true);}
    @PostMapping("/etl/run") public Object etl(@RequestAttribute Actor actor){return etl.run(actor);}
    @GetMapping("/etl/runs") public Object runs(){return admin.list("etlRuns");}
    @PostMapping("/models/train") public Object train(@RequestAttribute Actor actor){return predictions.train(actor);}
    @GetMapping("/models") public Object models(){return predictions.models();}
    @GetMapping("/analytics") public Object analytics(@RequestParam(defaultValue="0")long termId){return dashboard.analytics(termId);}
    @GetMapping("/audit") public Object audit(@RequestParam(required=false)String from,@RequestParam(required=false)String to,@RequestParam(defaultValue="0")long actorId){String start=from==null?LocalDate.now().minusDays(30).toString():LocalDate.parse(from).toString(),end=to==null?LocalDate.now().toString():LocalDate.parse(to).toString();return admin.audit(start,end,actorId);}
    @GetMapping("/settings") public Object settings(){return admin.settings();}
    @PutMapping("/settings") public Object settings(@RequestAttribute Actor actor,@Valid @RequestBody Requests.Settings r){admin.settings(actor,r);return Map.of("ok",true,"message","Settings saved. Run ETL to refresh analytics and predictions.");}
}
