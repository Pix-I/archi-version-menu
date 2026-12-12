# Generate

Archi Toolbox > **Generate** creates a view of a diagram type. It is in the model tree's
menu (on a model, a folder or a view) and in a view's menu.

* With a **view** selected (or open), the menu lists only the diagram types that view's
  type connects to: the `connectedDiagrams` of its `diagramType` property, in
  `config/model/diagram-types.json` (see [rules.md](rules.md#diagram-types)). A view
  without a known `diagramType` property gets every diagram type.
* With a model or a folder selected, the menu lists every diagram type.

Choosing a type asks for the new view's **name** and the **folder** it goes in (the
Views folder or one inside it). The new view gets the `diagramType` property, so Generate
on it later offers the types it connects to. It opens once created, and Edit > Undo
removes it.

What the view holds:

* When a view is selected and a **generate rule** makes the chosen type from that
  view's type, the new view is a copy of the selected view, without the elements the
  rule removes. It shows the same model elements and relationships (nothing new is created
  in the model), in the same places. The connections of a removed element go with it.
  Anything nested inside a removed element stays, in the same place on the view. Notes
  and groups are kept.
* When figures are **selected on the open view**, only those are copied (and only when
  the rule keeps them), with the connections between them. A selected figure nested in
  one that isn't selected stays in the same place on the view.
* Otherwise (no view selected, or no generate rule for that pair of types) the new view
  is **empty**.

## Generate rules

The rules are in `config/model/generate/`, in as many `.json` files as you like. Each
file is an array of rules:

```json
[
  {
    "diagramType": ["Application Architecture Diagram"],
    "from": ["Business Architecture Diagram"],
    "removeElements": ["$BusinessElements$"],
    "keepElements": ["business-actor", "business-object"],
    "description": "Every business element is left out except the actors and the business objects."
  }
]
```

| Field | Required | Meaning |
|---|---|---|
| `diagramType` | yes | The diagram types the rule generates (a list of names from `diagram-types.json`). |
| `from` | yes | The diagram types of the view it generates from (a list). Each must list each `diagramType` in its `connectedDiagrams`. |
| `removeElements` | yes | The element types left out of the new view, written as in the rules: a type (`business-role` or `BusinessRole`), a group such as `$BusinessElements$`, `"any"`, or a list of them. |
| `keepElements` | no | Element types kept even though `removeElements` names them. |
| `description` | no | A note for whoever writes the rules; Archi doesn't show it. |

A pair of diagram types (from, to) can have one generate rule only. The build stops with a
clear message when a rule names an unknown diagram type or element type, when `from`
isn't connected to `diagramType`, or when two rules generate the same pair.

The files are read when the plugin is built: rebuild and reinstall the plugin after a
change. The sample rules are in `sampleconfig/model/generate/`; like the validation rules,
they are copied into `config/` only when `config/model/generate/` doesn't exist yet.

## The sample rules

| File | From | Generates | Leaves out |
|---|---|---|---|
| `Business to application.json` | Business Architecture Diagram | Application Architecture Diagram | Every business element except business actors and business objects |
| `Application to technical.json` | Application Architecture Diagram | Technical Architecture Diagram | Every business element |
