# MalawiHub partner distribution

This folder and the `/embed/` files provide a lightweight distribution path for third-party websites.

## Public partner page
- https://malawihub.pages.dev/partners/

## Embed widget
Partners can add the following snippet where the widget should appear:

```html
<div id="malawihub-resources"></div>
<script src="https://malawihub.pages.dev/embed/malawihub.js" data-theme="light" data-height="560"></script>
```

Optional attributes:
- `data-theme="dark"` selects the dark appearance.
- `data-height="560"` sets the initial height in pixels (the widget resizes itself).

The widget is intentionally a directory of links, not a proxy for private services. It does not collect visitor identity or send partner-site analytics to MalawiHub. The actual resources open on the canonical MalawiHub website. Never embed admin pages, authentication flows, private dashboards or student records.

## Operational notes
- Keep all destinations on the canonical HTTPS origin.
- Test the embed on mobile and desktop after deployment.
- If a partner uses a strict Content Security Policy, they may need to allow `https://malawihub.pages.dev` in `script-src` and `frame-src`.
- Do not promise an API or direct third-party data integration yet; a documented, versioned public API requires a separate security and data-governance design.
