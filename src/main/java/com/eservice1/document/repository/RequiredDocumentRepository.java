package com.eservice1.document.repository;

import com.eservice1.document.entity.RequiredDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface RequiredDocumentRepository
        extends JpaRepository<RequiredDocument, Long> {

    List<RequiredDocument> findByServiceId(Long serviceId);

    List<RequiredDocument> findByServiceIdOrderByDisplayOrderAscIdAsc(Long serviceId);

    List<RequiredDocument> findByServiceIdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long serviceId);

    boolean existsByService_IdAndDocumentName(
            Long serviceId,
            String documentName
    );

    boolean existsByService_IdAndDocumentNameIgnoreCase(
            Long serviceId,
            String documentName
    );

    boolean existsByService_IdAndDocumentNameIgnoreCaseAndIdNot(
            Long serviceId,
            String documentName,
            Long id
    );
    @Transactional
    @Modifying
    @org.springframework.data.jpa.repository.Query(
            "DELETE FROM RequiredDocument d WHERE d.service.id = :serviceId"
    )
    void deleteByService_Id(
            @org.springframework.data.repository.query.Param("serviceId")
            Long serviceId
    );
}