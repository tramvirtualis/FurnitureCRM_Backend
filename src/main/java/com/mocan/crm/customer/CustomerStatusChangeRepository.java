package com.mocan.crm.customer;

import org.springframework.data.jpa.repository.JpaRepository;

interface CustomerStatusChangeRepository extends JpaRepository<CustomerStatusChange, Long> {
}
