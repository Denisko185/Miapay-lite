package com.miapay.miapaylite.operator;

public class UnknownAccountException extends RuntimeException {

	public UnknownAccountException(String phoneNumber) {
		super("No operator account for phone number " + phoneNumber);
	}

}
