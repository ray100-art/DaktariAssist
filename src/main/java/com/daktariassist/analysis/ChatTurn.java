package com.daktariassist.analysis;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatTurn(
        @NotBlank @Pattern(regexp = "user|assistant", message = "role must be user or assistant") String role,
        @NotBlank @Size(max = 2000) String content
) {
}
