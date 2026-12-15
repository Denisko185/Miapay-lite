package com.miapay.miapaylite.auth;

import java.util.Locale;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.miapay.miapaylite.operator.OperatorAccountService;

@Service
public class AuthService {

	private final UserRepository users;
	private final OperatorAccountService operatorAccounts;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final String fakeHashedPwd;

	public AuthService(UserRepository users, OperatorAccountService operatorAccounts, PasswordEncoder passwordEncoder,
			JwtService jwtService) {
		this.users = users;
		this.operatorAccounts = operatorAccounts;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.fakeHashedPwd = passwordEncoder.encode("fake@password");
	}

	@Transactional
	public RegisterResponse register(RegisterRequest request) {
		String email = normalizeEmail(request.email());
		// Already canonical E.164: the request validation refuses anything else.
		String phoneNumber = request.phoneNumber();

		// Fast path for the common case. The UNIQUE constraints remain the real guard.
		if (users.existsByEmail(email)) {
			throw new EmailAlreadyUsedException(email);
		}
		if (users.existsByPhoneNumber(phoneNumber)) {
			throw new PhoneNumberAlreadyUsedException(phoneNumber);
		}

		String passwordHash = passwordEncoder.encode(request.password());

		User user;
		try {
			// saveAndFlush: the INSERT must happen here, otherwise the constraint violation
			// would only surface at commit time, outside this try/catch.
			user = users.saveAndFlush(new User(email, phoneNumber, passwordHash, request.role()));
		}
		catch (DataIntegrityViolationException ex) {
			// A concurrent registration won the race. The name of the violated constraint says on which field.
			if (violatesPhoneConstraint(ex)) {
				throw new PhoneNumberAlreadyUsedException(phoneNumber);
			}
			throw new EmailAlreadyUsedException(email);
		}

		operatorAccounts.openAccount(user.getPhoneNumber(), user.getRole().getInitialBalance());

		return new RegisterResponse(user.getId(), user.getEmail(), user.getRole());
	}

	public LoginResponse login(LoginRequest request) {
		String email = normalizeEmail(request.email());

		User user = users.findByEmail(email).orElse(null);
		String hashedPwd = (user != null) ? user.getPasswordHash() : fakeHashedPwd;
		boolean isMatch = passwordEncoder.matches(request.password(), hashedPwd);
		if (user == null || !isMatch) {
			throw new InvalidCredentialsException();
		}
		return new LoginResponse(jwtService.generateToken(user), "Bearer", jwtService.expiresInSeconds());
	}

	// PostgreSQL's message quotes the constraint name (see V3__phone_numbers.sql). Anything else is the email constraint.
	private static boolean violatesPhoneConstraint(DataIntegrityViolationException ex) {
		String message = NestedExceptionUtils.getMostSpecificCause(ex).getMessage();
		return message != null && message.contains("uq_users_phone_number");
	}

	private String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

}
