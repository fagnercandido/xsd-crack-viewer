<p align="center">
  <img src="src/main/resources/META-INF/pluginIcon.svg" width="80" height="80" alt="XSD Crack Viewer"/>
</p>

<h1 align="center">XSD Crack Viewer</h1>

<p align="center">
  <strong>A beautiful, interactive visual graph viewer for XSD schema files.</strong><br/>
  Inspired by <a href="https://jsoncrack.com">jsoncrack.com</a> — but for XSD.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/version-1.5.1-blueviolet" alt="Version"/>
  <img src="https://img.shields.io/badge/IntelliJ-2024.3%2B-blue?logo=intellij-idea&logoColor=white" alt="IntelliJ"/>
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin"/>
  <img src="https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white" alt="Java"/>
  <img src="https://img.shields.io/badge/License-MIT-green" alt="License"/>
</p>

<p align="center">
  <a href="https://github.com/fagnercandido">
    <img src="https://img.shields.io/badge/GitHub-fagnercandido-181717?logo=github&logoColor=white" alt="GitHub"/>
  </a>
  <a href="https://www.linkedin.com/in/fagner-souza-candido/">
    <img src="https://img.shields.io/badge/LinkedIn-Fagner%20Candido-0A66C2?logo=linkedin&logoColor=white" alt="LinkedIn"/>
  </a>
</p>

---

## What is XSD Crack Viewer?

XSD Crack Viewer transforms complex XML Schema Definition files into **interactive, visual node graphs** right inside your IntelliJ IDE. Instead of scrolling through walls of XML tags, you get a clear, color-coded visual hierarchy that you can explore by expanding, collapsing, searching, and filtering nodes.

### The Problem

XSD files can be massive, deeply nested, and span multiple files via imports/includes. Reading them as raw XML is tedious and error-prone.

### The Solution

Open any `.xsd` file and click the **"XSD Graph"** tab — instantly see the full schema hierarchy as an interactive, color-coded graph.

<p align="center">
  <img src="docs/screenshot-simple.png" width="100%" alt="XSD Crack Viewer — Simple view"/>
  <br/><em>Simple view — collapsed schema with root node, include, and element</em>
</p>

<p align="center">
  <img src="docs/screenshot-expanded.png" width="100%" alt="XSD Crack Viewer — Expanded view"/>
  <br/><em>Expanded view — multi-file schema with imports, complexTypes, and simpleTypes</em>
</p>

---

## Features

### Interactive Node Graph
- **Color-coded nodes** for every XSD element type (20+ types supported)
- **Type + name in the header** — e.g. `complexType: TNFe`, `element: infNFe`
- **Smooth Bezier curve** connections between nodes
- **Dark theme** — easy on the eyes

### Search
- **Ctrl+F** to search elements by name, type, attributes, or documentation
- **Real-time filtering** as you type
- **Enter / Shift+Enter** to navigate between results
- **Yellow glow highlight** on matching nodes
- Automatically expands the path to reveal found nodes

### Import/Include Resolution
- **Automatically parses** referenced XSD files (`xs:import`, `xs:include`)
- Resolves relative `schemaLocation` paths
- Prevents circular import loops
- Multi-file schemas are merged into a single graph

### Cardinality Labels
- Shows **minOccurs/maxOccurs** on edges (e.g. `0..*`, `1..1`, `0..1`)
- Displayed as pills on the connection lines, similar to UML diagrams

### Export to PNG
- **Save the graph as a PNG image** for documentation, presentations, or code reviews
- Includes all visible nodes with a watermark

### Node Type Filters
- **Show/hide node types** using checkboxes (element, complexType, simpleType, etc.)
- Instantly re-layouts the graph when toggling filters

### Properties Panel
- **Full node details** on the right side panel
- Shows ALL attributes (not just the first 5)
- Full documentation text (not truncated)
- File path for multi-file schemas
- Line number, children count, and unused status

### Breadcrumb Path
- Shows the **full path from root to selected node** at the bottom
- Format: `schema:nfe > element:NFe > complexType:TNFe > sequence > element:infNFe`

### Keyboard Shortcuts
| Shortcut | Action |
|---|---|
| `Ctrl+F` | Focus search field |
| `+` / `-` | Zoom in / out |
| `Ctrl+0` | Fit to view |
| `Enter` | Expand/collapse selected node |
| `Arrow keys` | Navigate between visible nodes |
| `Escape` | Deselect / clear search |

### Minimap
- **Mini overview map** in the bottom-right corner
- Shows all nodes as colored dots
- Viewport indicator shows your current position
- Toggle on/off from the toolbar

### Color Legend
- **Visual legend** accessible from the toolbar
- Shows all node type colors, edge types, and keyboard shortcuts

### Unused Type Detection
- Highlights **unreferenced complexType/simpleType** with an orange "UNUSED" badge
- Helps identify dead code in your schemas
- Count shown in the status bar

### Expand / Collapse
- **Starts collapsed** — only root node visible
- **Toggle button** or **double-click** to expand/collapse
- **Child count badges** on expandable nodes
- **Expand All / Collapse All** from toolbar
- **Stable layout** on expand/collapse — no jarring zoom changes

### Navigate to Source
- **Right-click** any node > **"Go to Element in XSD"**
- Jumps to the exact line in the text editor
- Works across files for imported/included schemas

### XSD Documentation Support
- **`xs:documentation`** content extracted and displayed inline
- Full text in the Properties panel, truncated preview in nodes

---

## Node Color Legend

| Color | Node Type |
|-------|-----------|
| Blue (`#4FC3F7`) | `element` |
| Purple (`#CE93D8`) | `complexType`, `complexContent` |
| Green (`#81C784`) | `simpleType` |
| Orange (`#FFB74D`) | `attribute`, `attributeGroup` |
| Gray (`#90A4AE`) | `sequence`, `choice`, `all`, `group` |
| Pink (`#F48FB1`) | `restriction`, `extension` |
| Red (`#E09090`) | `import`, `include` |
| Cyan (`#80DEEA`) | `enumeration` |
| Lavender (`#B39DDB`) | `union`, `list` |
| Mint (`#A5D6A7`) | `any`, `anyAttribute`, `simpleContent` |
| Silver (`#B0BEC5`) | `schema` |

**Solid lines** = parent-child relationships
**Dashed lines** = type references
**Cardinality labels** = minOccurs..maxOccurs on edges

---

## Installation

### From Disk (Build from source)

1. Clone this repository:
   ```bash
   git clone https://github.com/fagnercandido/xsd-crack-viewer.git
   cd xsd-crack-viewer
   ```
2. Build the plugin:
   ```bash
   ./gradlew buildPlugin
   ```
3. In IntelliJ IDEA: **Settings** > **Plugins** > ⚙️ > **Install Plugin from Disk...**
4. Select `build/distributions/xsd-crack-viewer-1.5.1.zip`
5. Restart IntelliJ IDEA

## Usage

1. Open any `.xsd` file in IntelliJ IDEA
2. Click the **"XSD Graph"** tab at the bottom of the editor
3. Explore the schema:
   - **Ctrl+F** to search for elements
   - Click **▶** on a node to expand its children
   - **Right-click** a node > **"Go to Element in XSD"** to navigate to source
   - **Drag** nodes to rearrange
   - **Scroll** to zoom in/out
   - Check the **Properties** panel on the right for full details
4. Use the toolbar for quick actions:
   - **Zoom In / Zoom Out / Fit View**
   - **Expand All / Collapse All**
   - **Export PNG** — save the graph as an image
   - **Minimap** — toggle overview map
   - **Legend** — show color legend and shortcuts
5. Use **filters** to show/hide node types (element, complexType, etc.)

## Building from Source

### Prerequisites

- **Java 21+** (JDK)
- **Git**

### Build

```bash
git clone https://github.com/fagnercandido/xsd-crack-viewer.git
cd xsd-crack-viewer
./gradlew buildPlugin
```

The plugin ZIP will be at `build/distributions/xsd-crack-viewer-1.5.1.zip`.

### Run in Sandbox (Development)

```bash
./gradlew runIde
```

This launches a sandboxed IntelliJ IDEA instance with the plugin pre-installed.

### Verify Plugin

```bash
./gradlew verifyPlugin
```

Runs the IntelliJ Plugin Verifier against multiple IDE versions.

## Tech Stack

- **Kotlin 2.1.0** — plugin source language
- **IntelliJ Platform Gradle Plugin 2.11.0** — modern build toolchain
- **IntelliJ Platform SDK** — editor integration
- **Java2D** — custom graph rendering with anti-aliased painting
- **DOM/SAX** — namespace-aware, XXE-protected XSD parsing
- **Gradle 8.13** — build system

## Compatibility

| IntelliJ Platform | Verified |
|---|---|
| IntelliJ IDEA 2024.3 (243) | ✅ Compatible |
| IntelliJ IDEA 2025.1 (251) | ✅ Compatible |
| IntelliJ IDEA 2025.2 (252) | ✅ Compatible |
| IntelliJ IDEA 2025.3 (253) | ✅ Compatible |
| IntelliJ IDEA 2026.1 (261) | ✅ Compatible |
| WebStorm, PyCharm, etc. | ✅ All JetBrains IDEs |

**Dynamic Plugin**: Can be enabled/disabled without IDE restart.

## Security

- **XXE Protection**: XML parsing is hardened against XML External Entity attacks
- **No network access**: The plugin is 100% offline
- **No telemetry**: No data is collected or transmitted
- **Read-only**: Never modifies your files

## Author

**Fagner Candido**

- [GitHub](https://github.com/fagnercandido)
- [LinkedIn](https://www.linkedin.com/in/fagner-souza-candido/)

## License

MIT License. See [LICENSE](LICENSE) for details.

---

<p align="center">
  Made with ❤️ for developers who work with XSD schemas
</p>
