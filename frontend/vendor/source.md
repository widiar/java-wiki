# Cinematic Flow

[Upstream class, revision ac207ae9ba271f806af29f4047f7def7c4bd0852](https://github.com/widiar/cinematic-flow/blob/ac207ae9ba271f806af29f4047f7def7c4bd0852/cinematic-flow.js)

Original SHA-256 `a48d38af2346f849193de13bc7cc97a32521816eb6015c4193bf93844538893a`. The owner authorized modification and bundling in DMS.

The local ES module exports the Canvas class only. It preserves zero coordinates, disables audio and interaction when requested, scopes mouse releases to the originating canvas, emits move and connect operations to the DMS editor, draws draw.io-style port handles that connect by drag and snap to the nearest target port, and disposes global listeners, frames and timers. The Vue adapter owns presentation, playback and persisted data.

The DMS editor also uses local curve hit testing, selected endpoint handles and reconnect events. Reconnecting updates the existing edge in Vue so its ID, label, branch, timing and color survive the move.

In the editor, selected nodes expose eight square resize handles outside the connector ports. The engine previews dimensions while dragging and commits a single resize on release. Double-click hit testing covers nodes, curves and their text badges. Node and connection sublabels are optional.

The editor draws a selection rectangle with Shift + drag on empty space. It outlines selected nodes, previews a common drag offset, and reports one move on release. Vue owns selection membership, copy/paste and undo history.
