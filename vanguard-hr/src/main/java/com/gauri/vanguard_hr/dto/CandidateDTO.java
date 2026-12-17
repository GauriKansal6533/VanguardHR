package com.gauri.vanguard_hr.dto;

import lombok.Data;

@Data
public class CandidateDTO {

    private Long id;
    private String name;
    private String resumeText;
    private String email;
}