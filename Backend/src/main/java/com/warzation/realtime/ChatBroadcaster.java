package com.warzation.realtime;

import com.warzation.application.world.ChatService;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.WebSocketSession;

/**
 * Avisos de comunicação no canal do mundo: o chat ou o anúncio do país
 * mudou (só para os cidadãos dele) e chegou mensagem (só para o
 * destinatário). O cliente busca de novo por HTTP.
 */
@Component
public class ChatBroadcaster {

    private final SessionRegistry registry;
    private final RealtimeSender sender;
    private final ChatService chatService;
    private final com.warzation.application.world.MessageService messageService;

    public ChatBroadcaster(SessionRegistry registry, RealtimeSender sender, ChatService chatService,
            com.warzation.application.world.MessageService messageService) {
        this.messageService = messageService;
        this.registry = registry;
        this.sender = sender;
        this.chatService = chatService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatChanged(ChatService.ChatChanged event) {
        ServerMessage message = ServerMessage.of(ServerMessage.Types.COUNTRY_CHAT, null, event.worldId(),
                Map.of("countryId", event.countryId()));
        for (WebSocketSession session : registry.sessionsIn(WorldStateBroadcaster.channel(event.worldId()))) {
            registry.playerOf(session.getId())
                    .filter(player -> chatService.isMember(event.worldId(), event.countryId(), player.id()))
                    .ifPresent(player -> sender.send(session, message));
        }
    }

    /** Mensagem privada ou de Estado: só o destinatário recebe o aviso, com quantas não leu. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInboxChanged(com.warzation.application.world.MessageService.InboxChanged event) {
        for (WebSocketSession session : registry.sessionsIn(WorldStateBroadcaster.channel(event.worldId()))) {
            registry.playerOf(session.getId())
                    .filter(player -> event.accountIds().contains(player.id()))
                    .ifPresent(player -> sender.send(session, ServerMessage.of(ServerMessage.Types.INBOX, null,
                            event.worldId(), Map.of("unread", messageService.unread(event.worldId(), player.id())))));
        }
    }
}
