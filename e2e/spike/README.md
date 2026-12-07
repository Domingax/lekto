# Scratch flows

A flow written here is an **instrument**, not a test. It exists to answer a
question about the running app: does the bug reproduce, does this behaviour
hold, what does the hierarchy actually say. It is disposable by design, and
`.gitignore` keeps it out of the tree.

Two ways out of this directory, and no third:

- the question was about the device, and the flow is worth keeping → move it to
  `e2e/flows/<journey>.yaml`, add `tags`, `appId` and a `label:` per step, and
  let `:architecture:test` check it;
- the question was answered, or a Compose suite now covers it → delete it.

A flow left here is not "half-maintained": it is invisible to the lane, to the
architecture rule and to `check`.

```sh
mkdir -p e2e/spike
scripts/maestro-run e2e/spike/repro.yaml
maestro --device <serial> hierarchy | jq   # what the app really exposes
```
