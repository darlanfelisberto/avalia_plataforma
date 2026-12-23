package br.com.avalia.modelo.avaliacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record DocenteAvaliado(@Column(name = "id_turma") Integer turma,
                              @Column(name = "id_servidor") Integer servidor) implements Serializable {
}
