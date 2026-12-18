package br.com.avalia.modelo;

import java.io.Serial;
import java.io.Serializable;
import java.lang.reflect.ParameterizedType;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Transient;
import org.hibernate.proxy.HibernateProxy;

/** Identidade comum às entidades, sem adicionar atributos ao mapeamento JPA. */
public abstract class Model<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public abstract T getId();

    @Override
    public int hashCode() {
        return Objects.hashCode(getId());
    }

    @Transient
    @JsonIgnore
    public Class getClassParametized() {
        if(this.getId() != null) {
            return this.getId().getClass();
        }
        Class<?> generic = (Class<?>)  ((ParameterizedType)this.getClass().getGenericSuperclass()).getActualTypeArguments()[0];
        return generic;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        // se o id for algum tipo de int precisa verificar o tipo do objeto, mas se for somente uuid nao precisaria
        if (!(obj instanceof Model)) {
            return false;
        }
        Model other = (Model) obj;
        return Objects.equals(getId(), other.getId());
    }
}
