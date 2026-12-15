package com.miapay.miapaylite.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Email @Size(max = 255) String email,
		// Canonical E.164 only: "+", a non-zero first digit, 8 to 15 digits in total. No spaces or dashes to normalize.
		@NotBlank @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "must be in E.164 format, for example +22507000000") String phoneNumber,
		// BCrypt only uses the first 72 bytes of a password, so we refuse longer ones.
		@NotBlank @Size(min = 8, max = 72) String password,
		@NotNull Role role) {
}
