package com.mocan.crm.customer;

/**
 * Kênh khách biết đến công ty. Khớp CHECK constraint {@code ck_customers_source}.
 */
public enum CustomerSource {
	FACEBOOK,
	TIKTOK,
	WEBSITE,
	REFERRAL,
	SHOWROOM,
	OTHER
}
