# Editable icon assets

EasyKnack group title icons and Add-menu icons use the same SVG resource:

| Group | File under `src/main/resources/easyknack/icons/` |
| --- | --- |
| Formula | `group_formula.svg` |
| Instance | `group_instance.svg` |
| Spectral | `group_spectral.svg` |
| Partial | `group_partial.svg` |

The classifier and cache live in `ui/GroupTitleIcon.java`; geometry belongs only
in the SVG files. Both the New commands and stored document groups use this map.

Shared icons belong to the external GLSwing library, under
`glswing-core/src/main/resources/com/vingame/glswing/icons/`:

- `node_group.svg`: ordinary groups, in titles and menus.
- `node_mirrored.svg`: mirrored node titles.
- `move_up.svg`, `move_down.svg`: Step Switch and numeric viewer/recorder row ordering.
- `filedialog_*.svg`, `search_*.svg`, `eyedropper.svg`, `link_icon.svg`: existing Core icons.

Edit with a text or SVG editor and save as Plain SVG. Use a square viewBox for group icons,
a transparent background and white monochrome paths/shapes; the program applies the
current theme tint. The SVG stays the editable source; contour icons use cached,
adaptive raster variants to retain their full visible size at small resolutions. The importer supports paths, rectangles, circles, ellipses,
lines, polylines and polygons, fills, ordinary strokes, transforms and clips.
Convert text and unsupported SVG effects to paths before saving.

Author group icons on a 16x16 viewBox. `node.titleIconSize=16` in
`src/main/resources/easyknack/themes/metrics.gltheme` sets their displayed size
in logical pixels independently of title height, shared with the mirror marker.
Title markers stay vertically centered and follow node zoom and display DPI.
Add-menu icons retain the menu control's own sizing.

Icons are cached after loading. Rebuild/copy application resources and restart
to see EasyKnack SVG changes. For Core resources, rebuild and locally install
GLSwing first; EasyKnack continues to consume its external Maven artifact.

In Eclipse, close EasyKnack, refresh the project (F5), then right-click
`EasyKnack Refresh Icons.launch` and choose **Run As > External Tools**.
The configuration runs `scripts/refresh-icons.ps1`: install the Core Maven artifact
with tests skipped, then copy application resources to `target/classes`. It does
not rebuild the audio host, installer or application JAR. Start the normal
`EasyKnack.launch` afterwards. Both projects must be imported as `easy-knack` and
`GLSwing`; the script also accepts `-CoreRoot`, `-JdkHome` and `-Maven` overrides
when run from PowerShell. `-CheckTools` checks paths without rebuilding.

Checkbox marks, disclosure/slider chevrons, borders, ports and graph curves are
parametric control/rendering primitives rather than icon assets. Their width,
geometry and colors continue to follow their theme/control settings. Branding
retains the supplied PNG splash and PNG/ICO application artwork used by Windows.
