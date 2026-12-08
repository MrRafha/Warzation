package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.AuctionService;
import com.warzation.application.world.WorldCommandResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Leilões de diamantes e de fábricas (Docs/01, seção 5.5). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/auctions")
public class AuctionController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final AuctionService auctions;

    public AuctionController(AuctionService auctions) {
        this.auctions = auctions;
    }

    public record BidRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull @Positive Long amount) {
    }

    public record ListRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String factoryId) {
    }

    @GetMapping
    public AuctionService.AuctionsView view(@CurrentPlayer Player player, @PathVariable String worldId) {
        return auctions.view(player, worldId);
    }

    @PostMapping("/diamonds/bid")
    public ResponseEntity<AuctionService.AuctionResult> bidDiamonds(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody BidRequest request) {
        return respond(auctions.bidDiamonds(player, UUID.fromString(request.commandId()), worldId,
                request.amount()));
    }

    @PostMapping("/factories")
    public ResponseEntity<AuctionService.AuctionResult> list(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody ListRequest request) {
        return respond(auctions.list(player, UUID.fromString(request.commandId()), worldId, request.factoryId()));
    }

    @PostMapping("/factories/{auctionId}/bid")
    public ResponseEntity<AuctionService.AuctionResult> bidFactory(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String auctionId, @Valid @RequestBody BidRequest request) {
        int amount = (int) Math.min(Integer.MAX_VALUE, request.amount());
        return respond(auctions.bidFactory(player, UUID.fromString(request.commandId()), worldId, auctionId,
                amount));
    }

    private static ResponseEntity<AuctionService.AuctionResult> respond(AuctionService.AuctionResult result) {
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
