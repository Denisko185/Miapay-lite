package com.miapay.miapaylite;

import java.util.concurrent.ThreadLocalRandom;

public final class TestData {

	private TestData() {
	}

	// Canonical E.164: "+225" then 11 random digits. Phone numbers are UNIQUE, and the test database is shared
	// by all tests of a run, so the 10^11 possible values make a collision practically impossible.
	public static String uniquePhone() {
		return "+225" + String.format("%011d", ThreadLocalRandom.current().nextLong(100_000_000_000L));
	}

}
