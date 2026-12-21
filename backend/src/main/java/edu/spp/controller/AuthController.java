package edu.spp.controller;
import edu.spp.model.*;
import edu.spp.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth; public AuthController(AuthService a) {auth=a;}
    @PostMapping("/login") public Object login(@Valid @RequestBody Requests.Login r) {return auth.login(r);}
    @PostMapping("/logout") public Object logout(@RequestAttribute Actor actor) {auth.logout(actor);return Map.of("ok",true);}
    @PostMapping("/change-password") public Object password(@RequestAttribute Actor actor,@Valid @RequestBody Requests.Password r) {auth.password(actor,r);return Map.of("ok",true,"message","Password changed. Please sign in again.");}
}
