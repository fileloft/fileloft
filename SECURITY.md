# Security policy

Fileloft processes files that may contain personal or confidential data, so we take security reports seriously.

## Supported versions

Fileloft is in early development (pre-1.0). Only the latest release receives security fixes.

| Version        | Supported |
| -------------- | --------- |
| Latest release | Yes       |
| Older releases | No        |

## Reporting a vulnerability

**Please do not report security issues in public GitHub issues, discussions or pull requests.**

Report them privately through GitHub's private vulnerability reporting:

1. Go to the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Fill in the form.

Please include:

- A description of the issue and its impact.
- Steps to reproduce, or a proof of concept.
- The Fileloft version and how you run it (Docker image, jar, or the hosted website).
- Any files needed to reproduce the issue. **Use synthetic test files only, never real personal data.**

## What to expect

- We aim to acknowledge reports within 7 days.
- We will keep you informed while we investigate and fix the issue.
- Once a fix is released, we will publish a security advisory and credit you, unless you prefer to stay anonymous.

## Scope

Examples of issues we especially want to hear about:

- File contents leaking into logs, error messages, disk or network.
- Data from one session being visible to another.
- Malicious files (zip bombs, XML attacks, crafted PDFs) causing crashes, excessive resource use or code execution.
- Injection through column names, file names or other user input.
- Weaknesses in the hosted website's session handling, CSRF protection or rate limiting.
