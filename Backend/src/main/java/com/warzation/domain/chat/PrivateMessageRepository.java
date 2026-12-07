package com.warzation.domain.chat;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrivateMessageRepository extends JpaRepository<PrivateMessage, String> {

    /**
     * Recebidas e enviadas, as mais recentes primeiro. A mensagem de Estado
     * aparece para quem enviou só na cópia que mandou a si mesmo.
     */
    @Query("select m from PrivateMessage m where m.worldId = :worldId and (m.recipientAccountId = :accountId"
            + " or (m.senderAccountId = :accountId and m.stateCountryId is null)) order by m.sentAt desc, m.id desc")
    List<PrivateMessage> inbox(@Param("worldId") String worldId, @Param("accountId") String accountId,
            Pageable page);

    List<PrivateMessage> findByWorldIdAndRecipientAccountIdAndReadAtIsNull(String worldId, String recipientAccountId);

    long countByWorldIdAndRecipientAccountIdAndReadAtIsNull(String worldId, String recipientAccountId);

    Optional<PrivateMessage> findFirstByWorldIdAndSenderAccountIdAndStateCountryIdIsNullOrderBySentAtDesc(
            String worldId, String senderAccountId);

    Optional<PrivateMessage> findFirstByWorldIdAndStateCountryIdOrderBySentAtDesc(String worldId,
            String stateCountryId);
}
