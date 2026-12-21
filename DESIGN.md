---
name: Semester
description: A calm academic workspace for progress, explainable estimates, and timely support.
colors:
  pine: "#163d32"
  pine-deep: "#102e26"
  green: "#2c6551"
  leaf: "#d3e6b4"
  chart-primary: "#326a51"
  chart-quiz: "#7b8c4f"
  paper: "#f7f8f5"
  white: "#fff"
  ink: "#24352d"
  muted: "#647168"
  line: "#e2e7df"
  sage: "#eef3e9"
  amber: "#936011"
  amber-bg: "#fff4db"
  red: "#a04434"
  red-bg: "#fbede8"
  track-ink: "#3e6b47"
  track: "#91b08a"
  watch: "#d8aa54"
  attention: "#ba6652"
typography:
  headline:
    fontFamily: "'Segoe UI', system-ui, sans-serif"
    fontSize: "30px"
    fontWeight: 650
    lineHeight: 1.25
    letterSpacing: "-0.035em"
  title:
    fontFamily: "'Segoe UI', system-ui, sans-serif"
    fontSize: "18px"
    fontWeight: 650
    lineHeight: 1.25
    letterSpacing: "-0.02em"
  body:
    fontFamily: "'Segoe UI', system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.55
  label:
    fontFamily: "'Segoe UI', system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 500
    lineHeight: 1.55
  action:
    fontFamily: "'Segoe UI', system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 600
    lineHeight: 1.4
  metric:
    fontFamily: "'Segoe UI', system-ui, sans-serif"
    fontSize: "28px"
    fontWeight: 650
    lineHeight: 1.2
    letterSpacing: "-0.03em"
rounded:
  surface: "14px"
  control: "7px"
  inset: "8px"
  tag: "5px"
spacing:
  compact: "8px"
  inset: "12px"
  mobile: "18px"
  stack: "20px"
  panel-gap: "22px"
  panel: "24px"
  section: "28px"
  desktop-gutter: "38px"
components:
  button-primary:
    backgroundColor: "{colors.pine}"
    textColor: "{colors.white}"
    typography: "{typography.action}"
    rounded: "{rounded.control}"
    padding: "9px 15px"
  button-primary-hover:
    backgroundColor: "#285344"
  button-secondary:
    backgroundColor: "{colors.white}"
    textColor: "{colors.ink}"
    typography: "{typography.action}"
    rounded: "{rounded.control}"
    padding: "9px 15px"
  button-secondary-hover:
    backgroundColor: "{colors.sage}"
  button-ghost:
    backgroundColor: "transparent"
    textColor: "{colors.green}"
    typography: "{typography.action}"
    padding: "5px 0"
  button-danger:
    backgroundColor: "{colors.red}"
    textColor: "{colors.white}"
    typography: "{typography.action}"
    rounded: "{rounded.control}"
    padding: "9px 15px"
  field:
    backgroundColor: "{colors.white}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    padding: "10px 12px"
  panel:
    backgroundColor: "{colors.white}"
    textColor: "{colors.ink}"
    rounded: "{rounded.surface}"
    padding: "24px"
  nav-item:
    textColor: "#d0dfd4"
    rounded: "{rounded.inset}"
    padding: "11px 14px"
  nav-item-active:
    backgroundColor: "{colors.leaf}"
    textColor: "{colors.pine-deep}"
  badge-attention:
    backgroundColor: "{colors.red-bg}"
    textColor: "{colors.red}"
    rounded: "{rounded.tag}"
    padding: "4px 8px"
  badge-watch:
    backgroundColor: "{colors.amber-bg}"
    textColor: "{colors.amber}"
    rounded: "{rounded.tag}"
    padding: "4px 8px"
  badge-track:
    backgroundColor: "{colors.sage}"
    textColor: "{colors.track-ink}"
    rounded: "{rounded.tag}"
    padding: "4px 8px"
---

# Design System: Semester

<!-- Scan-mode record of the built frontend/styles.css and shared frontend/app.js patterns. Verified against local synthetic-data captures in .impeccable/review. The finish review returned ship for the five requested fixes. -->

## Overview

**Creative North Star: "The Academic Advising Register"**

Semester is a calm academic workspace: pine navigation frames a warm white working area, with compact evidence, clear charts, and supportive actions close together. The user confirmed this direction and a code-led implementation.

The built system favors readable records and restrained surfaces. Estimates remain advisory, carry uncertainty, and lead toward support; risk colors accompany words and icons. The working name is Semester; the project description is Student Performance Predictor.

**Key Characteristics:**

- Pine navigation and a paper workspace.
- Compact Segoe UI hierarchy and aligned numeric records.
- Clear, distinguishable charts with table alternatives.
- Supportive status language and responsive stacking.

## Colors

The palette combines deep pine, pale leaf and sage surfaces, quiet neutral dividers, and restrained support-state colors. Frontmatter values are authoritative.

### Primary

- **Pine / Deep Pine:** navigation, primary actions, selected navigation text, and chart tooltips.
- **Academic Green / Pale Leaf:** links and controls; the pale leaf marks the active navigation item.
- **Chart Green / Quiz Olive:** the primary chart series and its contrasting secondary series.

### Secondary

- **Attention Terracotta / Watch Amber / Track Sage:** support distributions; their lighter backgrounds and darker text form the corresponding badges.

### Neutral

- **Paper / White:** the workspace and its panels, forms, and top bar.
- **Ink / Muted:** main content and supporting explanations.
- **Line / Pale Sage:** separators and quiet advisory or contextual surfaces.

**The Evidence Pairing Rule.** Support states use text and an icon alongside color; chart series use labels and different line or point treatments.

## Typography

**Body and interface font:** Segoe UI, with system-ui and sans-serif fallbacks. There is no separate reusable display face. Consolas is limited to raw audit values.

### Hierarchy

- **Headline:** page titles; reduces to (27px) at narrower widths.
- **Title:** panel and section headings; panel titles reduce to (16px) on mobile.
- **Body:** general reading, with paragraphs capped at (75ch).
- **Label / Action:** field labels, navigation context, buttons, and concise supporting information.
- **Metric:** summary values; uses tabular numerals. Table values also align with tabular numerals.
- Supporting data uses (10–13px) text; subsection headings use (15px).

**The Compact Hierarchy Rule.** Establish priority through size, weight, placement, and whitespace within the shared interface family.

## Layout

The desktop shell has a fixed left sidebar (232px), an (81px) top bar, and a centered content area capped at (1500px). Content and top bar share horizontal gutters. Summary metrics form a four-column strip; common evidence layouts pair a wide chart with a narrower support panel or use two equal columns. Panels and tables use consistent internal padding and thin separators.

At (1200px) and below, gutters and panel padding contract. At (1000px) and below, the sidebar narrows to (195px), paired panels and subject cards stack, and the top bar shortens. At (720px) and below, the sidebar becomes an off-canvas (232px) drawer, headings and actions stack, metrics form two columns, forms become one column, and content uses mobile gutters. At (1600px) and above, charts gain height.

Wide records and prerequisite maps keep local horizontal scrolling rather than compressing their contents. On mobile, wide tables display a scroll hint. Chart heights are (238px) normally, (215px) on mobile, and (275px) on large screens.

## Elevation & Depth

Panels are flat at rest: white surfaces, paper surroundings, and line-colored borders carry the structure. A single soft shadow (0 12px 32px rgb(21 45 33 / .09)) lifts dialogs, visible mobile navigation, and toast feedback. Dialog backdrops dim the workspace with translucent deep pine.

**The Flat Workspace Rule.** Keep routine evidence panels flat; reserve elevation for temporary foreground UI.

## Shapes

Panels and summary strips use the surface radius. Controls use the smaller control radius; advisory blocks, navigation items, and inset containers use the inset radius; compact badges use the tag radius. Data tables retain square cells and straight separators inside their enclosing panel. Avatars are circular. Icons are inline SVG outlines, generally (20px), with smaller versions beside compact data and actions.

## Components

### Buttons

Compact, solid primary actions use pine with white text and a lighter pine hover. Secondary actions use white, ink, and a line border, changing to sage on hover. Ghost actions are green text with reduced padding. Danger actions use the attention red. Buttons have a minimum height of (39px); small variants use (32px). Disabled buttons reduce opacity.

### Chips

Support badges pair an outline icon with “Needs attention,” “Keep an eye,” or “On track.” They use the corresponding pale background and darker status text. Neutral tags indicate missing predictions or contextual counts.

### Cards / Containers

White, bordered panels use the surface radius and panel padding, contracting at responsive breakpoints. Table panels remove outer padding and contain their toolbar, scroll region, and footer. Advisory insets use pale sage with an information icon and concise explanatory text.

### Inputs / Fields

Fields use white backgrounds, a muted green-gray stroke, the control radius, and a minimum height of (41px). Labels sit above controls; help text sits below. Errors appear in a pale terracotta message region. Standard keyboard focus is an olive outline (3px) offset by (4px); search uses a green focus-within outline so the whole search control is visible.

### Navigation

The pine sidebar contains labeled SVG links. Hover adds a lighter pine surface; the current page uses pale leaf and deep pine with aria-current. On mobile, the closed drawer is inert and aria-hidden. Opening moves focus to its current link; closing or Escape restores focus to the toggle. The toggle exposes aria-expanded.

### Charts and records

The primary trend is a solid green line with circular points and a faint area fill; the quiz series is olive, dashed (5px / 4px), and uses rotated-square points. Charts have labeled series, a percentage axis, restrained grid lines, and no animation. Each chart includes an expandable data table. Tables use muted uppercase column headers, sortable controls, row hover, and readable horizontal overflow.

### Prerequisite map

Outlined subject nodes sit on a pale graph field. Fill and stroke distinguish mastered foundations, gaps, and the current subject; text explains their meaning. Keyboard focus strengthens the node stroke, and Enter or Space exposes the same relationship explanation as a click.

## Do's and Don'ts

### Do:

- **Do** keep pine navigation, the paper workspace, and white evidence panels in their established roles.
- **Do** pair support colors with words and icons, and show estimates with their uncertainty.
- **Do** preserve the solid green and dashed olive chart distinction and the chart table alternative.
- **Do** stack panels and forms at the built breakpoints, retaining local scrolling for wide records.
- **Do** preserve visible keyboard focus and the mobile drawer’s focus and inert behavior.

### Don't:

- **Don't** communicate a support state through color alone.
- **Don't** present an estimate as a penalty or a certainty.
- **Don't** add shadows to routine evidence panels.
- **Don't** hide wide table columns to fit the mobile viewport.
