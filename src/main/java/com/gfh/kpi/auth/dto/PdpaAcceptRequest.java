package com.gfh.kpi.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record PdpaAcceptRequest(@NotBlank String version) {
}
