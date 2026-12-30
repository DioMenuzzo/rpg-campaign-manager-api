package com.rpgmanager.common.exception;

/** Login com e-mail ou senha errados (HTTP 401). A mensagem não diz qual dos dois errou, de propósito. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("E-mail ou senha inválidos");
    }
}
