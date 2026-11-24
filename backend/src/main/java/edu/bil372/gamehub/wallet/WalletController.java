package edu.bil372.gamehub.wallet;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.CurrentActor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {
    private final CurrentActor actor;
    private final WalletService service;

    public WalletController(CurrentActor actor, WalletService service) {
        this.actor = actor;
        this.service = service;
    }

    @GetMapping
    public WalletService.WalletView wallet() {
        return service.view(actor.requireActive().userId());
    }

    @GetMapping("/entries")
    public PageResponse<WalletService.WalletEntry> entries(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        long userId = actor.requireActive().userId();
        return service.entries(userId, PageParams.parse(page, size));
    }
}
