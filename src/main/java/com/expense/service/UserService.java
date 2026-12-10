
package com.expense.service;

import com.expense.dao.UserDAO;
import com.expense.exception.ValidationException;
import com.expense.model.User;
import com.expense.util.PasswordUtil;

import java.util.Locale;
import java.util.regex.Pattern;

public class UserService {

    private static final Pattern EMAIL =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final UserDAO userDAO;

    public UserService() {
        this(new UserDAO());
    }

    public UserService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public void register(String name,
                         String email,
                         String password) throws Exception {

        if (name == null || name.isBlank()) {
            throw new ValidationException("Name is required.");
        }

        String cleanName = name.trim();

        if (cleanName.length() > MAX_NAME_LENGTH) {
            throw new ValidationException(
                    "Name must be 100 characters or fewer."
            );
        }

        if (email == null || email.isBlank()) {
            throw new ValidationException("Email is required.");
        }

        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);

        if (cleanEmail.length() > MAX_EMAIL_LENGTH
                || !EMAIL.matcher(cleanEmail).matches()) {

            throw new ValidationException("Enter a valid email.");
        }

        if (password == null
                || password.length() < MIN_PASSWORD_LENGTH) {

            throw new ValidationException(
                    "Password must contain at least 6 characters."
            );
        }

        if (userDAO.emailExists(cleanEmail)) {
            throw new ValidationException(
                    "Email is already registered."
            );
        }

        User user = new User(
                cleanName,
                cleanEmail,
                PasswordUtil.hashPassword(password)
        );

        userDAO.saveWithDefaultCategories(
                user,
                CategoryService.defaultCategories()
        );
    }

    public User login(String email, String password) throws Exception {

        if (email == null || email.isBlank()
                || password == null || password.isEmpty()) {

            throw new ValidationException(
                    "Email and password are required."
            );
        }

        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);

        if (cleanEmail.length() > MAX_EMAIL_LENGTH
                || !EMAIL.matcher(cleanEmail).matches()) {

            return null;
        }

        User user = userDAO.findByEmail(cleanEmail);

        if (user == null
                || !PasswordUtil.verifyPassword(
                        password,
                        user.getPasswordHash())) {

            return null;
        }

        if (PasswordUtil.needsUpgrade(user.getPasswordHash())) {

            user.setPasswordHash(
                    PasswordUtil.hashPassword(password)
            );

            userDAO.update(user);
        }

        return user;
    }
}
