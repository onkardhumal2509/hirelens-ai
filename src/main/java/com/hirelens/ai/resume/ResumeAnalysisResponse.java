package com.hirelens.ai.resume;

import java.util.List;

public record ResumeAnalysisResponse(
		int overallScore,
		String summary,
		String roleFit,
		List<String> skills,
		List<String> strengths,
		List<String> improvementSuggestions,
		List<String> matchedSkills,
		List<String> missingSkills) {
}
