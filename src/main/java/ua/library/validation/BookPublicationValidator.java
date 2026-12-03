package ua.library.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.library.model.Book;

public class BookPublicationValidator implements ConstraintValidator<ValidBookPublication, Book> {

    private String message;

    @Override
    public void initialize(ValidBookPublication annotation) {
        this.message = annotation.message();
    }

    @Override
    public boolean isValid(Book book, ConstraintValidatorContext context) {
        if (book == null || book.author() == null) {
            return true;
        }
        if (book.publishedYear() >= book.author().getBirthYear()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode("publishedYear")
                .addConstraintViolation();
        return false;
    }
}