package com.pixlabs.archi.enterprisetoolkit.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.emf.ecore.EClass;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.archimatetool.model.IArchimateDiagramModel;
import com.archimatetool.model.IArchimateConcept;
import com.archimatetool.model.IArchimateElement;
import com.archimatetool.model.IArchimateFactory;
import com.archimatetool.model.IArchimateModel;
import com.archimatetool.model.IArchimatePackage;
import com.archimatetool.model.IArchimateRelationship;
import com.archimatetool.model.IDiagramModelArchimateConnection;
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

    /**
     * The new view (not yet in the model), how many figures were left out, the model changes
     * the view needs (elements and relationships created by "connect", applied before the
     * view is added), what they created, how many existing relationships "connect" drew, and
     * notes on what couldn't be done.
     */
    public record Generated(IArchimateDiagramModel view, int removed, List<EditsCommand.Edit> modelEdits,
            List<String> created, int reused, List<String> notes) {

        public Generated(IArchimateDiagramModel view, int removed) {
            this(view, removed, List.of(), List.of(), 0, List.of());
        }
    }

    private static final IArchimateFactory F = IArchimateFactory.eINSTANCE;
    private static final int GAP = 40;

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
            if(!generation.connects().isEmpty() && source.getArchimateModel() != null) {
                Connector connector = new Connector(view, source.getArchimateModel());
                for(DiagramTypes.Connect connect : generation.connects()) {
                    connector.connect(connect);
                }
                return new Generated(view, removed, connector.edits, connector.created, connector.reused, connector.notes);
            }
        }
        return new Generated(view, removed);
    }

    /** Applies the "connect" entries of a generation rule to the new view. */
    private static final class Connector {
        final IArchimateDiagramModel view;
        final IArchimateModel model;
        final List<EditsCommand.Edit> edits = new ArrayList<>();
        final List<String> created = new ArrayList<>();
        final List<String> notes = new ArrayList<>();
        int reused;
        /** Elements created by this generation, by type and normalised name. */
        final Map<String, IArchimateElement> made = new HashMap<>();

        Connector(IArchimateDiagramModel view, IArchimateModel model) {
            this.view = view;
            this.model = model;
        }

        void connect(DiagramTypes.Connect connect) {
            EClass relationshipType = (EClass)IArchimatePackage.eINSTANCE.getEClassifier(connect.relationship());
            EClass otherType = (EClass)IArchimatePackage.eINSTANCE.getEClassifier(connect.otherType());
            if(relationshipType == null || otherType == null) {
                return;
            }
            List<IDiagramModelArchimateObject> figures = new ArrayList<>();
            for(var it = view.eAllContents(); it.hasNext();) {
                if(it.next() instanceof IDiagramModelArchimateObject figure && figure.getArchimateElement() != null
                        && connect.types().contains(figure.getArchimateElement().eClass().getName())) {
                    figures.add(figure);
                }
            }
            for(IDiagramModelArchimateObject figure : figures) {
                IArchimateElement element = figure.getArchimateElement();
                List<IArchimateRelationship> existing = new ArrayList<>();
                for(IArchimateRelationship relationship : connect.otherIsSource() ? element.getTargetRelationships() : element.getSourceRelationships()) {
                    IArchimateConcept other = connect.otherIsSource() ? relationship.getSource() : relationship.getTarget();
                    if(relationship.eClass() == relationshipType && other.eClass() == otherType) {
                        existing.add(relationship);
                    }
                }
                int placed = 0;
                if(!existing.isEmpty()) {
                    for(IArchimateRelationship relationship : existing) {
                        IArchimateElement other = (IArchimateElement)(connect.otherIsSource() ? relationship.getSource() : relationship.getTarget());
                        IDiagramModelArchimateObject otherFigure = figureOf(other);
                        if(otherFigure == null) {
                            otherFigure = place(other, figure, placed++);
                        }
                        draw(relationship, connect.otherIsSource() ? otherFigure : figure, connect.otherIsSource() ? figure : otherFigure);
                        reused++;
                    }
                    continue;
                }
                String name = connect.nameFor(element.getName());
                IArchimateElement other = named(otherType, name);
                boolean isNew = other == null;
                if(isNew) {
                    other = (IArchimateElement)F.create(otherType);
                    other.setName(name);
                    id(other);
                }
                IArchimateConcept from = connect.otherIsSource() ? other : element;
                IArchimateConcept to = connect.otherIsSource() ? element : other;
                if(!RelationshipMigration.rules.allowed(from, to, relationshipType)) {
                    notes.add("\"" + element.getName() + "\" was not linked: ArchiMate doesn't allow " + RelationshipMigration.name(relationshipType)
                            + " from " + from.eClass().getName() + " to " + to.eClass().getName() + ".");
                    continue;
                }
                if(isNew) {
                    IArchimateElement add = other;
                    IFolder folder = model.getDefaultFolderForObject(add);
                    edits.add(new EditsCommand.Edit(() -> folder.getElements().add(add), () -> folder.getElements().remove(add)));
                    made.put(key(otherType, name), add);
                    created.add(name);
                }
                IArchimateRelationship relationship = (IArchimateRelationship)F.create(relationshipType);
                id(relationship);
                IFolder folder = model.getDefaultFolderForObject(relationship);
                edits.add(new EditsCommand.Edit(() -> {
                    folder.getElements().add(relationship);
                    relationship.connect(from, to);
                }, () -> {
                    relationship.disconnect();
                    folder.getElements().remove(relationship);
                }));
                IDiagramModelArchimateObject otherFigure = figureOf(other);
                if(otherFigure == null) {
                    otherFigure = place(other, figure, placed++);
                }
                draw(relationship, connect.otherIsSource() ? otherFigure : figure, connect.otherIsSource() ? figure : otherFigure);
            }
        }

        /** An element of the type with that name: one created by this generation, or one in the model. */
        private IArchimateElement named(EClass type, String name) {
            IArchimateElement made = this.made.get(key(type, name));
            if(made != null) {
                return made;
            }
            for(var it = model.eAllContents(); it.hasNext();) {
                if(it.next() instanceof IArchimateElement element && element.eClass() == type
                        && DuplicateNames.normalise(element.getName()).equals(DuplicateNames.normalise(name))) {
                    return element;
                }
            }
            return null;
        }

        private static String key(EClass type, String name) {
            return type.getName() + "/" + DuplicateNames.normalise(name);
        }

        /** The figure showing the element on the new view, or null. */
        private IDiagramModelArchimateObject figureOf(IArchimateElement element) {
            for(var it = view.eAllContents(); it.hasNext();) {
                if(it.next() instanceof IDiagramModelArchimateObject figure && figure.getArchimateElement() == element) {
                    return figure;
                }
            }
            return null;
        }

        /** Draws the element next to the figure (above it, or below when there is no room), the nth one for that figure. */
        private IDiagramModelArchimateObject place(IArchimateElement element, IDiagramModelArchimateObject next, int n) {
            IBounds b = next.getBounds();
            int w = b.getWidth() > 0 ? b.getWidth() : 120;
            int h = b.getHeight() > 0 ? b.getHeight() : 55;
            int y = b.getY() - h - GAP;
            if(y < 0) {
                y = b.getY() + h + GAP;
            }
            IDiagramModelArchimateObject figure = F.createDiagramModelArchimateObject();
            figure.setArchimateElement(element);
            figure.setBounds(b.getX() + n * (w + 20), y, w, h);
            id(figure);
            ((IDiagramModelContainer)next.eContainer()).getChildren().add(figure);
            return figure;
        }

        /** Draws the relationship between the figures, unless it already is. */
        private void draw(IArchimateRelationship relationship, IDiagramModelArchimateObject from, IDiagramModelArchimateObject to) {
            for(IDiagramModelConnection connection : from.getSourceConnections()) {
                if(connection instanceof IDiagramModelArchimateConnection c && c.getArchimateRelationship() == relationship && c.getTarget() == to) {
                    return;
                }
            }
            IDiagramModelArchimateConnection connection = F.createDiagramModelArchimateConnection();
            connection.setArchimateRelationship(relationship);
            id(connection);
            connection.connect(from, to);
        }

        private static void id(IIdentifier object) {
            if(object.getId() == null) {
                UUIDFactory.generateNewID(object);
            }
        }
    }

    /** The undoable step that puts the view in the folder. */
    public static EditsCommand add(IFolder folder, IArchimateDiagramModel view, String label) {
        return add(folder, new Generated(view, 0), label);
    }

    /** The undoable step that makes the model changes the view needs, then puts the view in the folder. */
    public static EditsCommand add(IFolder folder, Generated generated, String label) {
        List<EditsCommand.Edit> edits = new ArrayList<>(generated.modelEdits());
        IArchimateDiagramModel view = generated.view();
        edits.add(new EditsCommand.Edit(() -> folder.getElements().add(view), () -> folder.getElements().remove(view)));
        return new EditsCommand(label, edits);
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
