package com.arka.exceptions;

import lombok.Getter;

@Getter
public class UnsupportedReportFormatException extends RuntimeException {

    private final String format;
    private final String reportType;

    public UnsupportedReportFormatException(String format, String reportType) {
        super(String.format("No exporter found for format %s and type %s", format, reportType));
        this.format = format;
        this.reportType = reportType;
    }
}
