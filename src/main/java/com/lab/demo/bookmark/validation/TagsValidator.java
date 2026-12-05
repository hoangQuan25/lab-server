package com.lab.demo.bookmark.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.List;

public class TagsValidator implements ConstraintValidator<ValidTags, List<String>> {

	private static final int MAX_TAG_LENGTH = 50;

	@Override
	public boolean isValid(List<String> value, ConstraintValidatorContext context) {
		if (value == null) {
			return true;
		}
		for (String tag : value) {
			if (tag == null) {
				continue;
			}
			if (tag.trim().length() > MAX_TAG_LENGTH) {
				return false;
			}
		}
		return true;
	}
}
