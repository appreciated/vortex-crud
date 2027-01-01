# 14. Separate tenants in the datastore

Accepted, 2027-01. [All decisions](README.md)

## Context

With multi-tenancy, companies share an application and its database. None of them may reach the records of another, neither in views and forms nor through REST, GraphQL or a reference in a form. A filter in each route is easily forgotten.

## Decision

`JooqTenantDataStore` and `JpaTenantDataStore` bind a table to its tenant column. They limit all reads and writes to the current tenant, set it on new records and reject references to records of other tenants. Without a tenant they fail instead of showing everything.

The application supplies the tenant, and core doesn't know where it comes from. In Slotwell it is the company of the signed-in user or of the user who owns the API key. Only the public booking pages take it from the URL, because guests have no account.

## Consequences

- No header or URL selects the tenant of staff and API clients, so there is nothing to forge. If users can belong to several tenants later, a header or URL may select one, but the server has to check the membership.
- Custom queries skip the datastore and have to filter by tenant themselves.
- Indexes of large tables start with the tenant column.
