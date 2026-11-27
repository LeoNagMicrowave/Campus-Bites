package com.campusbites.model;

import java.util.List;

public record ApplicationDraft(String shopName, String reason, List<String> categories, boolean rulesAgreed) {}
