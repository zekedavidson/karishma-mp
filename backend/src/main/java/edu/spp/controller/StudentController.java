package edu.spp.controller;
import edu.spp.model.*;
import edu.spp.service.*;
import edu.spp.graph.GraphService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController
public class StudentController {
    private final DashboardService dash;private final PredictionService predictions;private final GraphService graph;
    public StudentController(DashboardService d,PredictionService p,GraphService g){dash=d;predictions=p;graph=g;}
    @GetMapping("/api/student/overview") public Object overview(@RequestAttribute Actor actor){return dash.overview(actor);}
    @GetMapping("/api/student/subjects/{offeringId}") public Object subject(@RequestAttribute Actor actor,@PathVariable long offeringId){return dash.detail(actor,offeringId);}
    @PostMapping("/api/student/subjects/{offeringId}/what-if") public Object whatIf(@RequestAttribute Actor actor,@PathVariable long offeringId,@Valid @RequestBody Requests.WhatIf r){return predictions.whatIf(actor,offeringId,r);}
    @GetMapping("/api/student/graph") public Object graph(@RequestAttribute Actor actor){return graph.graph(actor);}
    @GetMapping("/api/student/alerts") public Object alerts(@RequestAttribute Actor actor){return dash.alerts(actor);}
    @GetMapping("/api/subjects/graph") public Object sharedGraph(@RequestAttribute Actor actor){return graph.graph(actor);}
}
