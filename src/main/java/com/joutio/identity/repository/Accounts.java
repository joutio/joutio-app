package com.joutio.identity.repository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.Email;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Repository;
import org.jmolecules.ddd.integration.AssociationResolver;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface Accounts extends Repository<Account, AccountIdentifier>, AssociationResolver<Account, AccountIdentifier>, JpaSpecificationExecutor<Account> {

    Account save(Account account);

    Optional<Account> findByEmail(Email email);

    List<Account> findByIdIn(Collection<AccountIdentifier> ids);

    List<Account> findByStaffIsTrueAndDeletedAtIsNull();

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Account> findForChangeById(AccountIdentifier id);

    /** Les comptes signalés : ceux qui ont un signalement ouvert, ou tous ceux qui en ont reçu. */
    @Query("""
            select a from Account a where (a.openReports > 0 or (:closedToo = true and a.totalReports > 0))
            and (:suspendedOnly = false or exists (select s from a.suspensions s where s.reinstatedAt is null and (s.until is null or s.until > :now)))""")
    Page<Account> findReported(boolean closedToo, boolean suspendedOnly, Instant now, Pageable page);

    long countByOpenReportsGreaterThan(int openReports);

    @Query("select count(distinct a.id) from Account a join a.suspensions s where s.reinstatedAt is null and (s.until is null or s.until > :now)")
    long countSuspended(Instant now);

    @Query("select a.id from Account a join a.suspensions s where s.reinstatedAt is null and s.until <= :now")
    List<AccountIdentifier> findToReinstate(Instant now);

    @Query("select a.id from Account a join a.premiums p where p.revokedAt is null and p.expiredAt is null and p.until <= :now")
    List<AccountIdentifier> findWithOverduePremium(Instant now);
}
