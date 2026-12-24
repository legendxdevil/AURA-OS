# Engineering decisions

- Target a separate device. Keep the personal phone outside the test plan.
- Use Android Material 3 for new surfaces. Benchmark resource use before claiming improvements.
- Avoid root and integrity manipulation. Preserve platform permissions and thermal safeguards.
- Prefer fixed rules for known commands. Require local validation for model output. Speaker similarity cannot authorize unlocking.
- Use host checks for rapid feedback. Android build, power and device tests require separate evidence.
