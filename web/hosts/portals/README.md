# The traditional portals

The baseline for the side by side demo (SPEC-INC-10, 10e; [`docs/demo/README.md`](../../../docs/demo/README.md)): four
service portals, one per demo service, each built the way a separate team would build its own. Each has its own sign
in, its own navigation, and its own look, and reads the same mock service APIs Armature reads (`/demo/...`).

They are deliberately small: the comparison is only fair if each is no worse than a typical portal. They share no
code with each other or with Armature.

```bash
npm install
npm run dev      # http://localhost:4400, with the backend on :8080
```
