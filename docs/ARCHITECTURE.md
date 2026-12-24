# Command boundary

The host module converts a complete phrase to a typed request. The policy checks the input source, user and lock state, feature availability and parameter bounds. Only Allow can reach an executor. Clarify, Confirm and Unlock require a new request and fresh policy check.

The current host harness supplies simulated state. The Android preview connects two read-only queries. No write executor is connected. In Android, an isolated inference worker should only propose requests. A trusted service must derive caller identity and permissions from Android, bind confirmation to the active user and exact action, and recheck state at execution. Keep private data out of logs and external prompts.
