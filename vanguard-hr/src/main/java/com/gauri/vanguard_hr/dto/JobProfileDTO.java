package com.gauri.vanguard_hr.dto;

import lombok.Data;

@Data
public class JobProfileDTO {

    private Long id;
    private String title;
    private String description;
    private String requiredSkills;
}