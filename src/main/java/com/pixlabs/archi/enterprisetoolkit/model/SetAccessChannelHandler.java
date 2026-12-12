package com.pixlabs.archi.enterprisetoolkit.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.gef.commands.CommandStack;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.handlers.HandlerUtil;

import com.archimatetool.model.IArchimateConcept;
import com.archimatetool.model.IArchimateModel;
import com.pixlabs.archi.enterprisetoolkit.EditsCommand;

/**
 * Set access channel > (value), just under Set status: gives the selected elements (of
 * the types in access-channel.json) that access channel, replacing the one they had, or
 * removes it ("Clear"). One undoable step per model.
 */
public class SetAccessChannelHandler extends AbstractHandler {

    /** The command parameter holding the value; absent means clear. */
    public static final String VALUE_PARAMETER = "com.pixlabs.archi.enterprisetoolkit.setAccessChannel.value";

    @Override
    public Object execute(ExecutionEvent event) {
        ISelection selection = HandlerUtil.getCurrentSelection(event);
        if(!(selection instanceof IStructuredSelection structured)) {
            return null;
        }
        StatusProperty channel = StatusProperty.accessChannel();
        String value = event.getParameter(VALUE_PARAMETER);
        if(value != null && !channel.values().contains(value)) {
            return null;
        }
        Map<IArchimateModel, List<IArchimateConcept>> byModel = new LinkedHashMap<>();
        for(IArchimateConcept element : channel.elementsOf(structured.toList())) {
            if(element.getArchimateModel() != null) {
                byModel.computeIfAbsent(element.getArchimateModel(), m -> new ArrayList<>()).add(element);
            }
        }
        String label = value == null ? "Clear " + channel.propertyName() : "Set " + channel.propertyName() + " to " + value;
        for(Map.Entry<IArchimateModel, List<IArchimateConcept>> entry : byModel.entrySet()) {
            EditsCommand command = new EditsCommand(label, channel.editsFor(entry.getValue(), value));
            if(!command.canExecute()) {
                continue;
            }
            if(entry.getKey().getAdapter(CommandStack.class) instanceof CommandStack stack) {
                stack.execute(command);
            }
            else {
                command.execute();
            }
        }
        return null;
    }
}
