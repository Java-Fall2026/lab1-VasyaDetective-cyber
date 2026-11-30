package ua.library.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.library.model.Book;

public class BookPublicationValidator implements ConstraintValidator<ValidBookPublication, Book> {
    @Override
    public boolean isValid(Book book, ConstraintValidatorContext context) {
        if (book == null || book.author() == null) {
            return true;
        }
        return book.publishedYear() >= book.author().getBirthYear();
    }
}
