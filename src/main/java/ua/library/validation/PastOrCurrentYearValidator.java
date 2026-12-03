package ua.library.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

public class PastOrCurrentYearValidator implements ConstraintValidator<PastOrCurrentYear, Integer> {

    @Override
    public boolean isValid(Integer year, ConstraintValidatorContext context) {
        return year == null || year <= LocalDate.now().getYear();
    }
}