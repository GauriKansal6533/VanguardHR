package com.gauri.vanguard_hr.repository;

import com.gauri.vanguard_hr.model.EmailMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmailMessageRepository extends JpaRepository<EmailMessage, Long> {

    List<EmailMessage> findTop100ByOrderByReceivedAtDescIdDesc();

    List<EmailMessage> findByCandidateIdOrderByReceivedAtAscIdAsc(Long candidateId);
}