package com.timecontour.ai.api.dto;

import java.time.LocalDate;
import java.util.UUID;

/** Содержание сменного отчёта, передаваемое в AI без персональных данных автора. */
public record RiskShiftReportFact(UUID id, LocalDate reportDate, String description) {}
