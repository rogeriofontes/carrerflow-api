package com.careerflow.application.dto;

import java.util.List;

/** {@code skillMatch} is the percentage of the posting skills the student has (case-insensitive). */
public record PostingMatchResponse(
        StudentProfileResponse student,
        List<String> matchedSkills,
        Double skillMatch
) {
}
