package com.joutio.moderation.repository;

import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

public interface ContentNotices extends Repository<ContentNotice, ContentNoticeIdentifier> {

    ContentNotice save(ContentNotice notice);

    Optional<ContentNotice> findById(ContentNoticeIdentifier id);

    List<ContentNotice> findAllBy(Pageable page);

    List<ContentNotice> findByStatus(NoticeStatus status, Pageable page);

    long countByStatus(NoticeStatus status);
}
