# api

Sample server responses, used as test fixtures (see [aktual-test/api](../aktual-test/api/CLAUDE.md)), plus `.rest` files for calling each endpoint by hand from the IDE's HTTP client.

When you add or change an API client, add or update a request in the matching `.rest` file in the same directory as its fixtures:

- Start each request with `###` and `# @name <dir>/<request>`.
- Use the variables from `http-client.private.env.json.example` (`{{ACTUAL_BASE_URL}}`, `{{ACTUAL_TOKEN}}`, `{{ACTUAL_MAIN_FILE_ID}}`, ...). Add any new one to the example with a dummy value. Never read or edit `http-client.private.env.json`.
- End each request with a `<> file.json` line for every fixture it can return.
