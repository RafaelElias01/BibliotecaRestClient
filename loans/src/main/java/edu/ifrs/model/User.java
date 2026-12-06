package edu.ifrs.model;

import com.fasterxml.jackson.annotation.JsonProperty;

// A senha so entra (cadastro e login); nunca sai nas respostas
public record User(Long id, String name, String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password) {
}
