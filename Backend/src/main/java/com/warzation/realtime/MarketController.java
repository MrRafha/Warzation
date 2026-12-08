package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.MarketService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.economy.Resource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mercado de recursos (Docs/01, seção 5.4). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/market")
public class MarketController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final MarketService market;

    public MarketController(MarketService market) {
        this.market = market;
    }

    public record SellRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Resource resource, @NotNull Long units, @NotNull Long price) {
    }

    public record BuyRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Long units) {
    }

    public record CancelRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    @GetMapping("/{resource}")
    public MarketService.MarketView view(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable Resource resource) {
        return market.view(player, worldId, resource);
    }

    @GetMapping("/{resource}/chart")
    public MarketService.ChartView chart(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable Resource resource, @RequestParam(defaultValue = "1") int days) {
        return market.chart(player, worldId, resource, days);
    }

    @PostMapping("/offers")
    public ResponseEntity<MarketService.MarketResult> sell(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody SellRequest request) {
        return respond(market.sell(player, UUID.fromString(request.commandId()), worldId, request.resource(),
                request.units(), request.price()));
    }

    @PostMapping("/offers/{offerId}/buy")
    public ResponseEntity<MarketService.MarketResult> buy(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String offerId, @Valid @RequestBody BuyRequest request) {
        return respond(market.buy(player, UUID.fromString(request.commandId()), worldId, offerId, request.units()));
    }

    @PostMapping("/offers/{offerId}/cancel")
    public ResponseEntity<MarketService.MarketResult> cancel(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String offerId, @Valid @RequestBody CancelRequest request) {
        return respond(market.cancel(player, UUID.fromString(request.commandId()), worldId, offerId));
    }

    private static ResponseEntity<MarketService.MarketResult> respond(MarketService.MarketResult result) {
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
