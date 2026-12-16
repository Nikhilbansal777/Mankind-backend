package com.mankind.mankindmatrixuserservice.repository;

import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CorporateAccountRepository extends JpaRepository<CorporateAccount, Long> {
}
