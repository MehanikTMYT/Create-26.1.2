# Git hygiene

- Forbidden: `git reset --hard`, `git clean`, `git push --force`, mass `git checkout -- .`/`git restore .`,
  rebases of pushed history, `git revert` of broad ranges.
- Stage explicit paths. Never `git add -A` without reviewing `git status` first: `run/`, `logs/`, `*.log`,
  `build/`, crash reports and unintended `src/generated/` churn must stay uncommitted.
- Push with `git push -u origin <branch>`; retry network failures with backoff, never force.
