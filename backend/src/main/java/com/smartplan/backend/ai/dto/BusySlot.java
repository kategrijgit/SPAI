package com.smartplan.backend.ai.dto;

/** Zajęty termin z kalendarza użytkownika, przekazywany do AI. */
public record BusySlot(
    String title,
    String date,
    String start,
    String end
) {}
