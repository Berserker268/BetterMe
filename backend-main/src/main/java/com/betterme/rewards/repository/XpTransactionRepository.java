
package com.betterme.rewards.repository;
import java.util.List;
import com.betterme.rewards.model.XpTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface XpTransactionRepository
        extends JpaRepository<XpTransaction, Long> {
    List<XpTransaction> findTop3ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    boolean existsByUserIdAndReferenceKey(
            Long userId,
            String referenceKey
    );
    List<XpTransaction> findByUserIdOrderByCreatedAtDesc(Long userId);}
