package br.com.avalia.modelo;

import br.com.avalia.dao.ConverterDAO;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.component.UIComponent;
import jakarta.faces.context.FacesContext;
import jakarta.faces.convert.Converter;
import jakarta.faces.convert.ConverterException;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.convert.FacesConverter;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.util.HashMap;
import java.util.Map;

@RequestScoped
@Named
@FacesConverter(value = "ds.modelConverter")
public class ModelConverter implements Converter<Model<?>> {

    public static final String SEPARATIOR_KEY = "@";

    static final private Map<Integer, Class<?>> classes = new HashMap<Integer, Class<?>>();

    @Inject private ConverterDAO converterDAO;

    @Override
    public Model<?> getAsObject(FacesContext facesContext, UIComponent uiComponent, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            String[] name = value.split(SEPARATIOR_KEY, 2);
            Class<?> entity = classes.get(Integer.parseInt(name[0]));
            if (name.length != 2 || entity == null) {
                throw new IllegalArgumentException("Identificador inválido");
            }
            Model<?> model = converterDAO.findBd(entity, entity.getMethod("getId").getReturnType(), name[1]);
            if (model == null) {
                throw new IllegalArgumentException("Registro não encontrado");
            }
            return model;
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            throw new ConverterException(new FacesMessage(FacesMessage.SEVERITY_ERROR,
                    "Seleção inválida.", "Selecione uma opção disponível."), e);
        }
    }

    @Override
    public String getAsString(FacesContext facesContext, UIComponent uiComponent, Model<?> model) {
        if(model == null) {
            return "";
        }
        return model.getClass().getName().hashCode() + SEPARATIOR_KEY + model.getId().toString();
    }

    public static void register(Class cla){
        classes.put(cla.getName().hashCode(),cla);
    }
}

