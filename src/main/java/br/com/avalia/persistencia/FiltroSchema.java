package br.com.avalia.persistencia;

import org.hibernate.boot.model.relational.Namespace;
import org.hibernate.boot.model.relational.Sequence;
import org.hibernate.mapping.Table;
import org.hibernate.tool.schema.spi.SchemaFilter;
import org.hibernate.tool.schema.spi.SchemaFilterProvider;

/** As migrations do auth e a view materializada ficam fora do DDL do Avalia. */
public final class FiltroSchema implements SchemaFilterProvider, SchemaFilter {
    @Override
    public boolean includeTable(Table tabela) {
        return !"auth".equals(tabela.getSchema()) && !("avaliacao".equals(tabela.getSchema())
                && "mv_pessoa_tipos_entidade".equals(tabela.getName()));
    }

    @Override
    public boolean includeNamespace(Namespace namespace) { return true; }

    @Override
    public boolean includeSequence(Sequence sequence) { return true; }

    @Override
    public SchemaFilter getCreateFilter() { return this; }

    @Override
    public SchemaFilter getDropFilter() { return this; }

    @Override
    public SchemaFilter getMigrateFilter() { return this; }

    @Override
    public SchemaFilter getTruncatorFilter() { return this; }

    @Override
    public SchemaFilter getValidateFilter() { return SchemaFilter.ALL; }
}
