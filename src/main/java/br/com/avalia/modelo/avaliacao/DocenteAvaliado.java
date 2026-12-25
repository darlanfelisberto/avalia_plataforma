package br.com.avalia.modelo.avaliacao;

import java.io.Serializable;

/** Chave usada na seleção de turma e docente e na consulta de participações. */
public record DocenteAvaliado(Integer turma, Integer servidor) implements Serializable {
}
