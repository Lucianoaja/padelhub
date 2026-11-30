package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The username or the password on the sign-in screen is wrong (401). The message never says which one,
 * so nobody can use the sign-in screen to find out which usernames exist.
 */
public class LoginFailedException extends PadelClubException {

    public LoginFailedException() {
        super(HttpStatus.UNAUTHORIZED, "Wrong username or password");
    }
}
