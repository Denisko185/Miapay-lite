package com.miapay.miapaylite.auth;

public class PhoneNumberAlreadyUsedException extends RuntimeException {

	public PhoneNumberAlreadyUsedException(String phoneNumber) {
		super("Phone number already used: " + phoneNumber);
	}

}
