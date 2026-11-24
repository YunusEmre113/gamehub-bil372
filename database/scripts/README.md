# database/scripts — synthetic data (TASK-015)

Standard-library Python only; rows are loaded with batch `INSERT`s through the `mysql` CLI.

1. As MySQL admin, once: edit the password in `synth_setup_root.sql`, then `mysql -u root -p < database/scripts/synth_setup_root.sql` (creates only `gamehub_synth`).
2. `cp synth.cnf.example synth.cnf` and set the same password (`synth.cnf` is git-ignored).
3. Offline checks: `python -m unittest database/scripts/test_generate_data.py`; preview counts: `python database/scripts/generate_data.py --dry-run --scale 1.0`.
4. Smoke: `python database/scripts/generate_data.py --db-config database/scripts/synth.cnf --init-schema --scale 0.02`
5. Full: use a fresh/empty schema (the generator refuses non-empty tables and never deletes), then `--scale 1.0`.
6. Re-audit any time: `--audit-only` (runs `audit_data.sql` + negative constraint checks).

Safety: the database name must contain `synth`; `gamehub` and `gamehub_task001_test` are refused.
Synthetic users share the local demo BCrypt hash from `database/seed/demo_seed.sql`; `SYSTEM` cannot log in.
