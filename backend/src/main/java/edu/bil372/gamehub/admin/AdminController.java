package edu.bil372.gamehub.admin;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.common.RequestFields;
import edu.bil372.gamehub.identity.CurrentActor;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** — SecurityConfig admits only enabled admins; requireAdmin() re-checks and gives the actor id. */
@RestController
public class AdminController {
    private final CurrentActor actor;
    private final AdminService service;

    public AdminController(CurrentActor actor, AdminService service) {
        this.actor = actor;
        this.service = service;
    }

    @GetMapping("/api/admin/users")
    public PageResponse<AdminService.AdminUser> users(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size,
            @RequestParam(name = "q", required = false) String q) {
        actor.requireAdmin();
        return service.users(q, PageParams.parse(page, size));
    }

    @PatchMapping("/api/admin/users/{userId}")
    public AdminService.AdminUser setLoginEnabled(@PathVariable("userId") String userId,
                                                  @RequestBody Map<String, Object> body) {
        long adminId = actor.requireAdmin().userId();
        return service.setLoginEnabled(adminId, RequestFields.id(userId, "userId"), body);
    }

    @PostMapping("/api/admin/topups")
    public ResponseEntity<AdminService.TopupReceipt> topup(@RequestBody Map<String, Object> body) {
        long adminId = actor.requireAdmin().userId();
        return ResponseEntity.status(HttpStatus.CREATED).body(service.topup(adminId, body));
    }

    @GetMapping("/api/admin/commissions")
    public AdminService.CommissionSettings commissions() {
        actor.requireAdmin();
        return service.commissions();
    }

    @PatchMapping("/api/admin/commissions/{kind}")
    public AdminService.CommissionSettings setCommission(@PathVariable("kind") String kind,
                                                         @RequestBody Map<String, Object> body) {
        actor.requireAdmin();
        return service.setCommission(kind, body);
    }
}
