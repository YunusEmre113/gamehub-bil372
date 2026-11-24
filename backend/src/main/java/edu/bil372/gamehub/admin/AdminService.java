package edu.bil372.gamehub.admin;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.common.RequestFields;
import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.PostingLeg;
import edu.bil372.gamehub.wallet.PostingSource;
import edu.bil372.gamehub.wallet.WalletDirectory;
import edu.bil372.gamehub.wallet.WalletPosting;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin functions (TASK-012): account enable/disable, demo top-up and the two commission rates. The admin
 * route itself is already restricted in SecurityConfig; each method also receives the acting admin's id.
 */
@Service
public class AdminService {
    public record AdminUser(String userId, String username, String email, boolean loginEnabled, boolean isAdmin,
                            String createdAt) {}

    public record TopupReceipt(String entryId, String targetUserId, String amount, String balance) {}

    public record CommissionSettings(String gameRate, String marketRate) {}

    static final int MAX_QUERY = 100;
    private static final BigDecimal MIN_TOPUP = new BigDecimal("0.01");

    private final AdminRepository admin;
    private final WalletPosting posting;
    private final WalletDirectory directory;
    private final CommissionRates rates;

    public AdminService(AdminRepository admin, WalletPosting posting, WalletDirectory directory, CommissionRates rates) {
        this.admin = admin;
        this.posting = posting;
        this.directory = directory;
        this.rates = rates;
    }

    public PageResponse<AdminUser> users(String rawQuery, PageParams page) {
        String query = RequestFields.optionalText(rawQuery, "q", MAX_QUERY);
        List<AdminUser> items = admin.users(query, page.size(), page.offset()).stream().map(AdminService::toDto).toList();
        return new PageResponse<>(items, page.page(), page.size(), admin.countUsers(query));
    }

    /**
     * Rules from docs/interfaces.md §4: SYSTEM, the acting admin's own account and the last enabled admin cannot
     * be disabled. SYSTEM is never changed at all (it must stay login-disabled, plan P-03).
     */
    @Transactional
    public AdminUser setLoginEnabled(long actingAdminId, long targetUserId, Map<String, Object> body) {
        RequestFields.onlyKeys(body, java.util.Set.of("loginEnabled"));
        boolean enabled = RequestFields.bool(body.get("loginEnabled"), "loginEnabled");
        List<Long> enabledAdmins = enabled ? List.of() : admin.lockEnabledAdmins();
        AdminRepository.AdminUserRow target = admin.lockUser(targetUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Kullanıcı bulunamadı."));
        if ("SYSTEM".equalsIgnoreCase(target.username())) {
            throw conflict("SYSTEM hesabı değiştirilemez.");
        }
        if (!enabled && target.userId() == actingAdminId) {
            throw conflict("Kendi admin hesabınızı kapatamazsınız.");
        }
        if (!enabled && target.admin() && target.loginEnabled()
                && enabledAdmins.size() <= 1 && enabledAdmins.contains(target.userId())) {
            throw conflict("Son etkin admin hesabı kapatılamaz.");
        }
        admin.setLoginEnabled(targetUserId, enabled);
        return toDto(admin.findUser(targetUserId).orElseThrow());
    }

    /** Demo balance only (DEMO_TOPUP ledger entry; actor = acting admin). Not a payment. */
    @Transactional
    public TopupReceipt topup(long actingAdminId, Map<String, Object> body) {
        RequestFields.onlyKeys(body, java.util.Set.of("targetUserId", "amount"));
        long targetUserId = RequestFields.id(body.get("targetUserId"), "targetUserId");
        BigDecimal amount = RequestFields.money(body.get("amount"), "amount", MIN_TOPUP);
        AdminRepository.AdminUserRow target = admin.findUser(targetUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Kullanıcı bulunamadı."));
        if ("SYSTEM".equalsIgnoreCase(target.username())) {
            throw conflict("SYSTEM platform cüzdanına demo bakiye yüklenemez.");
        }
        long walletId = directory.userWalletId(targetUserId);
        BigDecimal before = posting.lockWallets(List.of(walletId)).get(walletId);
        posting.postLocked(PostingSource.demoTopup(actingAdminId), List.of(new PostingLeg(walletId, amount)));
        long entryId = directory.lastEntryId(walletId);
        return new TopupReceipt(ApiFormats.id(entryId), ApiFormats.id(targetUserId), ApiFormats.money(amount),
                ApiFormats.money(before.add(amount)));
    }

    public CommissionSettings commissions() {
        return new CommissionSettings(ApiFormats.money(rates.gameRate()), ApiFormats.money(rates.marketRate()));
    }

    /** Only future sales use the new rate; game purchases and listings keep their own snapshots. */
    @Transactional
    public CommissionSettings setCommission(String kind, Map<String, Object> body) {
        String key = switch (kind) {
            case "GAME" -> AdminRepository.GAME_RATE_KEY;
            case "MARKET" -> AdminRepository.MARKET_RATE_KEY;
            default -> throw RequestFields.invalid("kind", "kind GAME veya MARKET olmalı.");
        };
        RequestFields.onlyKeys(body, java.util.Set.of("rate"));
        BigDecimal rate = RequestFields.rate(body.get("rate"), "rate");
        if (admin.updateSetting(key, rate) != 1 && admin.setting(key).isEmpty()) {
            throw new IllegalStateException("Missing platform setting " + key);
        }
        return commissions();
    }

    private static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    private static AdminUser toDto(AdminRepository.AdminUserRow row) {
        return new AdminUser(ApiFormats.id(row.userId()), row.username(), row.email(), row.loginEnabled(), row.admin(),
                ApiFormats.instant(row.createdAt()));
    }
}
