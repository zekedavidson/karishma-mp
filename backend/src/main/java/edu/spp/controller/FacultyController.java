package edu.spp.controller;
import edu.spp.model.*;
import edu.spp.model.Requests.Attendance;
import edu.spp.model.Requests.Score;
import edu.spp.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.*;
@RestController
@Validated
@RequestMapping("/api/faculty")
public class FacultyController {
    private final DashboardService dash;private final EntryService entry;
    public FacultyController(DashboardService d,EntryService e){dash=d;entry=e;}
    @GetMapping("/offerings") public Object offerings(@RequestAttribute Actor actor){return dash.offerings(actor);}
    @GetMapping("/offerings/{id}/students") public Object students(@RequestAttribute Actor actor,@PathVariable long id){return dash.students(actor,id);}
    @GetMapping("/offerings/{id}/trends") public Object trends(@RequestAttribute Actor actor,@PathVariable long id){return dash.trends(actor,id);}
    @GetMapping("/offerings/{id}/entry") public Object data(@RequestAttribute Actor actor,@PathVariable long id){return entry.entry(actor,id);}
    @PostMapping("/offerings/{id}/sessions") public Object session(@RequestAttribute Actor actor,@PathVariable long id,@Valid @RequestBody Requests.Session r){return Map.of("id",entry.session(actor,id,r));}
    @PutMapping("/sessions/{id}/attendance") public Object attendance(@RequestAttribute Actor actor,@PathVariable long id,@RequestBody @NotEmpty List<@Valid Attendance> rows){entry.attendance(actor,id,rows);return Map.of("ok",true);}
    @PostMapping("/offerings/{id}/assessments") public Object assessment(@RequestAttribute Actor actor,@PathVariable long id,@Valid @RequestBody Requests.Assessment r){return Map.of("id",entry.assessment(actor,id,r));}
    @PutMapping("/assessments/{id}/scores") public Object scores(@RequestAttribute Actor actor,@PathVariable long id,@RequestBody @NotEmpty List<@Valid Score> rows){entry.scores(actor,id,rows);return Map.of("ok",true);}
    @PostMapping("/offerings/{id}/import") public Object csv(@RequestAttribute Actor actor,@PathVariable long id,@RequestParam String kind,@RequestParam MultipartFile file)throws IOException{return entry.importCsv(actor,id,kind,file.getBytes());}
    @PostMapping("/offerings/{id}/finalize") public Object finalizeOffering(@RequestAttribute Actor actor,@PathVariable long id){entry.finalizeOffering(actor,id);return Map.of("ok",true);}
    @GetMapping("/alerts") public Object alerts(@RequestAttribute Actor actor){return dash.alerts(actor);}
    @PutMapping("/alerts/{id}") public Object acknowledge(@RequestAttribute Actor actor,@PathVariable long id,@Valid @RequestBody Requests.Alert r){dash.acknowledge(actor,id,r);return Map.of("ok",true);}
}
