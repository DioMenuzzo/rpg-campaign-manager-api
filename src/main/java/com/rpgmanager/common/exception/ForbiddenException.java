package com.rpgmanager.common.exception;

/** O usuário está autenticado e participa da campanha, mas o papel dele não permite a ação (HTTP 403). */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
