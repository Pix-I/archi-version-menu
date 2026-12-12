package com.pixlabs.archi.enterprisetoolkit.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.archimatetool.model.IArchimateDiagramModel;
import com.archimatetool.model.IArchimateFactory;
import com.archimatetool.model.IBounds;
import com.archimatetool.model.IConnectable;
import com.archimatetool.model.IDiagramModelArchimateObject;
import com.archimatetool.model.IDiagramModelConnection;
import com.archimatetool.model.IDiagramModelContainer;
import com.archimatetool.model.IDiagramModelObject;
import com.archimatetool.model.IFolder;
import com.archimatetool.model.IIdentifier;
import com.archimatetool.model.IProperty;
import com.archimatetool.model.util.UUIDFactory;
import com.pixlabs.archi.enterprisetoolkit.EditsCommand;
import com.pixlabs.archi.enterprisetoolkit.model.DiagramTypes.Generation;

/**
 * Builds the view of Archi Toolbox > Generate. With a source view and a generation rule,
 * the new view is a copy of the source view (same model elements and relationships, same
 * layout) without the elements the rule removes: their connections go with them, and what
 * was nested inside them stays, in the same place. Otherwise the new view is empty. Either
 * way it gets the diagramType property. When figures of the source view are selected, only
 * those are copied (and only if the rule keeps them).
 */
public final class ViewGenerator {

    /** The new view (not yet in the model) and how many element figures were left out. */
    public record Generated(IArchimateDiagramModel view, int removed) {
    }

    private ViewGenerator() {
    }

    public static Generated build(String name, String diagramType, IArchimateDiagramModel source, Generation generation) {
        return build(name, diagramType, source, generation, Set.of());
    }

    /** As above; with figures of the source view in only, the other figures are left out too. */
    public static Generated build(String name, String diagramType, IArchimateDiagramModel source, Generation generation,
            Set<? extends IDiagramModelObject> only) {
        IArchimateDiagramModel view = IArchimateFactory.eINSTANCE.createArchimateDiagramModel();
        view.setName(name);
        IProperty property = IArchimateFactory.eINSTANCE.createProperty();
        property.setKey(DiagramTypes.PROPERTY);
        property.setValue(diagramType);
        view.getProperties().add(property);
        int removed = 0;
        if(source != null && generation != null) {
            view.setConnectionRouterType(source.getConnectionRouterType());
            EcoreUtil.Copier copier = new EcoreUtil.Copier();
            Collection<EObject> copies = copier.copyAll(source.getChildren());
            copier.copyReferences();
            Set<EObject> selected = new HashSet<>();
            for(IDiagramModelObject object : only) {
                if(copier.get(object) != null) {
                    selected.add(copier.get(object));
                }
            }
            for(EObject copy : copies) {
                view.getChildren().add((IDiagramModelObject)copy);
            }
            for(var it = view.eAllContents(); it.hasNext();) {
                if(it.next() instanceof IIdentifier identifier) {
                    UUIDFactory.generateNewID(identifier);
                }
            }
            removed = filter(view, generation, selected);
        }
        return new Generated(view, removed);
    }

    /** The undoable step that puts the view in the folder. */
    public static EditsCommand add(IFolder folder, IArchimateDiagramModel view, String label) {
        return new EditsCommand(label, List.of(new EditsCommand.Edit(
                () -> folder.getElements().add(view), () -> folder.getElements().remove(view))));
    }

    /** Takes the removed elements out of the container (deepest first); returns how many. */
    private static int filter(IDiagramModelContainer container, Generation generation, Set<EObject> selected) {
        int removed = 0;
        for(IDiagramModelObject child : new ArrayList<>(container.getChildren())) {
            if(child instanceof IDiagramModelContainer inner) {
                removed += filter(inner, generation, selected);
            }
            boolean ruled = child instanceof IDiagramModelArchimateObject o && o.getArchimateElement() != null
                    && generation.removes(o.getArchimateElement().eClass().getName());
            if(ruled || !selected.isEmpty() && !selected.contains(child)) {
                IDiagramModelObject object = child;
                dropConnections(object);
                int index = container.getChildren().indexOf(object);
                IBounds at = object.getBounds();
                List<IDiagramModelObject> nested = object instanceof IDiagramModelContainer c ? new ArrayList<>(c.getChildren()) : List.of();
                container.getChildren().remove(object);
                for(IDiagramModelObject kept : nested) {
                    IBounds b = kept.getBounds();
                    kept.setBounds(at.getX() + b.getX(), at.getY() + b.getY(), b.getWidth(), b.getHeight());
                    container.getChildren().add(Math.min(index++, container.getChildren().size()), kept);
                }
                removed++;
            }
        }
        return removed;
    }

    /** Removes the connections to and from the object, and those attached to them. */
    private static void dropConnections(IConnectable connectable) {
        for(IDiagramModelConnection connection : List.copyOf(connectable.getTargetConnections())) {
            dropConnections(connection);
            connection.getSource().getSourceConnections().remove(connection);
            connectable.getTargetConnections().remove(connection);
        }
        for(IDiagramModelConnection connection : List.copyOf(connectable.getSourceConnections())) {
            dropConnections(connection);
            connection.getTarget().getTargetConnections().remove(connection);
            connectable.getSourceConnections().remove(connection);
        }
    }
}
