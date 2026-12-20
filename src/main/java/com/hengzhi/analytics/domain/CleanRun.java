package com.hengzhi.analytics.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "clean_run")
public class CleanRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime ranAt;

    @Column(nullable = false, length = 64)
    private String operator;

    @Column(nullable = false)
    private int scannedRows;

    @Column(nullable = false)
    private int trimmedRows;

    @Column(nullable = false)
    private int amountFixedRows;

    @Column(nullable = false)
    private int storeBoundRows;

    @Column(nullable = false)
    private int unknownStoreRows;

    @Lob
    @Column(nullable = false)
    private String detail;

    public Long getId() {
        return id;
    }

    public LocalDateTime getRanAt() {
        return ranAt;
    }

    public void setRanAt(LocalDateTime ranAt) {
        this.ranAt = ranAt;
    }

    public String getOperator() {
        return operator;
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }

    public int getScannedRows() {
        return scannedRows;
    }

    public void setScannedRows(int scannedRows) {
        this.scannedRows = scannedRows;
    }

    public int getTrimmedRows() {
        return trimmedRows;
    }

    public void setTrimmedRows(int trimmedRows) {
        this.trimmedRows = trimmedRows;
    }

    public int getAmountFixedRows() {
        return amountFixedRows;
    }

    public void setAmountFixedRows(int amountFixedRows) {
        this.amountFixedRows = amountFixedRows;
    }

    public int getStoreBoundRows() {
        return storeBoundRows;
    }

    public void setStoreBoundRows(int storeBoundRows) {
        this.storeBoundRows = storeBoundRows;
    }

    public int getUnknownStoreRows() {
        return unknownStoreRows;
    }

    public void setUnknownStoreRows(int unknownStoreRows) {
        this.unknownStoreRows = unknownStoreRows;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }
}
