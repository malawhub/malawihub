# MalawiHub independent product exports

These folders are **standalone static exports** prepared for independent hosting. Each product includes its own `index.html`, inline styling and inline calculator logic. They do not load MalawiHub root-level CSS, JavaScript, Supabase, analytics or other shared assets.

## Export-ready products

- `grade-calculator/`
- `study-timetable/`
- `currency-calculator/`
- `percentage-calculator/`
- `profit-calculator/`

## Deploy each as its own Cloudflare Pages project

For each product, create a separate Pages project connected to this GitHub repository and select the product folder as the **Root directory**. Use no build command and set the output directory to `/` (the selected root directory). Example root directories:

- `independent-products/grade-calculator`
- `independent-products/study-timetable`
- `independent-products/currency-calculator`
- `independent-products/percentage-calculator`
- `independent-products/profit-calculator`

Use a separate Pages project name for each product. A custom domain or subdomain can be attached later if the domain is owned and DNS is configured. Do not assume a custom domain exists.

## Important status

These are export-ready source folders inside the main repository. They are **not yet separate GitHub repositories or separately deployed Cloudflare Pages projects**. Creating and configuring external Pages projects requires access to the Cloudflare account and an explicit deployment step. The original MalawiHub tool routes remain unchanged.

## Shared brand

Use the approved MalawiHub master logo supplied by the owner. Do not redraw or alter the master logo. The logo asset itself has not been copied into these exports yet because the exact approved source file must be selected from the repository or supplied by the owner.
