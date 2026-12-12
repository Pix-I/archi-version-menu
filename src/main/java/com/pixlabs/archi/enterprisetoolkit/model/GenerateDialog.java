package com.pixlabs.archi.enterprisetoolkit.model;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import com.archimatetool.model.IFolder;

/** Asks for the generated view's name and the folder it goes in (the Views folder and the folders inside it). */
public class GenerateDialog extends Dialog {

    private final String title;
    private final String intro;
    private final IFolder views;
    private IFolder folder;
    private String name;

    private Text nameText;
    private TreeViewer tree;

    public GenerateDialog(Shell shell, String title, String intro, IFolder views, IFolder folder, String name) {
        super(shell);
        this.title = title;
        this.intro = intro;
        this.views = views;
        this.folder = folder == null ? views : folder;
        this.name = name;
    }

    public IFolder folder() {
        return folder;
    }

    public String name() {
        return name;
    }

    @Override
    protected void configureShell(Shell shell) {
        super.configureShell(shell);
        shell.setText(title);
    }

    @Override
    protected boolean isResizable() {
        return true;
    }

    @Override
    protected Control createDialogArea(Composite parent) {
        Composite area = (Composite)super.createDialogArea(parent);
        area.setLayout(new GridLayout(1, false));

        Label introLabel = new Label(area, SWT.WRAP);
        introLabel.setText(intro);
        GridDataFactory.fillDefaults().grab(true, false).hint(460, SWT.DEFAULT).applyTo(introLabel);

        new Label(area, SWT.NONE).setText("View name:");
        nameText = new Text(area, SWT.BORDER);
        nameText.setText(name == null ? "" : name);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(nameText);
        nameText.addModifyListener(e -> update());

        new Label(area, SWT.NONE).setText("Folder:");
        tree = new TreeViewer(area, SWT.BORDER | SWT.SINGLE);
        GridDataFactory.fillDefaults().grab(true, true).hint(SWT.DEFAULT, 260).applyTo(tree.getControl());
        tree.setContentProvider(new ITreeContentProvider() {
            @Override
            public Object[] getElements(Object input) {
                return ArrayContentProvider.getInstance().getElements(input);
            }

            @Override
            public Object[] getChildren(Object parent) {
                return ((IFolder)parent).getFolders().toArray();
            }

            @Override
            public Object getParent(Object element) {
                return ((IFolder)element).eContainer() instanceof IFolder parent ? parent : null;
            }

            @Override
            public boolean hasChildren(Object element) {
                return !((IFolder)element).getFolders().isEmpty();
            }
        });
        tree.setLabelProvider(new LabelProvider() {
            @Override
            public String getText(Object element) {
                return ((IFolder)element).getName();
            }
        });
        tree.setInput(new Object[] { views });
        tree.expandToLevel(folder, 0);
        tree.setSelection(new StructuredSelection(folder), true);
        tree.addSelectionChangedListener(e -> update());
        return area;
    }

    @Override
    protected void createButtonsForButtonBar(Composite parent) {
        createButton(parent, IDialogConstants.OK_ID, "Generate", true);
        createButton(parent, IDialogConstants.CANCEL_ID, IDialogConstants.CANCEL_LABEL, false);
        update();
    }

    private void update() {
        if(getButton(IDialogConstants.OK_ID) != null) {
            getButton(IDialogConstants.OK_ID).setEnabled(!nameText.getText().isBlank()
                    && tree.getStructuredSelection().getFirstElement() instanceof IFolder);
        }
    }

    @Override
    protected void okPressed() {
        name = nameText.getText().strip();
        if(((IStructuredSelection)tree.getSelection()).getFirstElement() instanceof IFolder chosen) {
            folder = chosen;
        }
        super.okPressed();
    }
}
