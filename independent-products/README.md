# MalawiHub product source folders

The following product pages are prepared for separate hosting:

- `grade-calculator/`
- `study-timetable/`
- `currency-calculator/`
- `percentage-calculator/`
- `profit-calculator/`
- `chemistry-calculator/`
- `gpa-calculator/`
- `assignment-cover/`

## Hosting

Each folder contains an `index.html` entry page. To host one through Cloudflare Pages, connect the repository to a Pages project, select the required folder as the Root directory, use no build command and set the output directory to `/`.

Suggested root directories:

- `independent-products/grade-calculator`
- `independent-products/study-timetable`
- `independent-products/currency-calculator`
- `independent-products/percentage-calculator`
- `independent-products/profit-calculator`
- `independent-products/chemistry-calculator`
- `independent-products/gpa-calculator`
- `independent-products/assignment-cover`

The GPA Calculator uses the existing Supabase project to load university grading scales. It therefore requires the existing public Supabase project URL/key and the GPA tables and read policies to remain available. No service-role key or private credential is included.

A custom domain or subdomain can be attached after the domain is owned and its DNS is configured.

## Brand asset

Use the owner-approved MalawiHub master logo without redrawing or altering it. The exact approved source image still needs to be identified before adding it to these product folders.

## Current status

These are source folders in the main repository. They are not separate GitHub repositories and are not yet live as separate Cloudflare Pages projects. The existing MalawiHub routes remain unchanged.

The Assignment Cover Generator includes its cover templates, university logo artwork and Word document export. Basic cover creation is available on the product page. Premium account checks and payments remain on the main MalawiHub site.
