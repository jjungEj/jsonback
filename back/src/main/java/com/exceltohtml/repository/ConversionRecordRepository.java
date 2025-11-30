package com.exceltohtml.repository;

import com.exceltohtml.entity.ConversionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ConversionRecordRepository extends JpaRepository<ConversionRecord, Long> {
}

