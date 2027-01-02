---
description: "Store plugin data in SQLite, MySQL or JSON with the same code. Write an entity class, then read and write its rows with a DataOperator."
---

# Data Storage

Modules and external plugins can both let UltiTools store their data. Write an entity class. Each object of it is one row in a table, and a `DataOperator` reads and writes the rows. The server owner decides whether the data goes to SQLite, MySQL, or JSON. Your code stays the same.

## Your First Entity {#first-entity}

This entity stores notes that players write:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerNote.java

- `@Table` is the table name. Start it with the name of your module or plugin, so that nobody else uses the same one.
- `@Column` is the column name. SQLite and MySQL store only fields that have this annotation.
- Every row has a text `id`, which comes from `BaseDataEntity`. If you insert a row without one, UltiTools fills in a random UUID.

This class stores and finds the notes:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerNoteStore.java

For everything an entity can have, see [Entities and Columns](./data/entities). For other ways to read and write, see [Reading and Writing Rows](./data/operations).

## In a Module {#in-a-module}

Get the operator in `registerSelf()`:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/NotesModule.java

UltiTools creates the table when you first get the operator. Do not get it in the constructor of the module. The module is not registered yet, and the call throws an exception. After your module is reloaded, do not keep using the operator of the old instance.

## In an External Plugin {#in-an-external-plugin}

An ordinary Paper plugin connects to UltiTools first and then gets the operator:

<<< @/../examples/src/main/java/com/ultikits/docs/storage/NotesPlugin.java

Put `depend: [UltiTools]` in `plugin.yml`. For details, see [External Plugin API](../advanced/external-plugin-api).

## Entity Registration {#entity-registration}

You do not register entities by hand. UltiTools finds every class with `@Table` in your JAR, in any package.

Two cases need one more step:

- The entity is in another library JAR. A module writes `@UltiToolsModule(additionalEntities = {PlayerNote.class})` on its main class. An external plugin calls `UltiToolsAPI.connect(this, PlayerNote.class)`.
- During development, your code is loaded from a class directory and not from a JAR. Then only the package of the main class and its subpackages are searched. Add entities from other packages as above.

Each entity belongs to one module or plugin. Registering or using the entity of another one gives the error `ULTI-3010`. If you need the data of another module, call a service that it offers, or use the [module event bus](../advanced/module-eventbus).

## Choosing the Storage {#choosing-a-backend}

The server owner sets `datasource.type` in the `config.yml` of UltiTools. The default is `sqlite`. A change needs a restart, and existing data is not moved to the new storage.

![How to choose the storage. If several servers share data, use MySQL. With one server, use JSON to open the data files and read them directly. Otherwise use SQLite, the default.](./data/choose-backend.svg)

To look at the data while debugging, go here:

| Storage | Data of a module | Data of an external plugin |
|---|---|---|
| SQLite | `plugins/UltiTools/sqliteDB/<module>.db` | `plugins/<plugin name>/data.db` |
| JSON | `plugins/UltiTools/data/<module>/<table>/<id>.json` | `plugins/<plugin name>/data/<table>/<id>.json` |
| MySQL | The database that the server owner configured | The same database |

On MySQL, all modules and plugins use the same database, and UltiTools adds no prefix to table names. Two plugins with the same table name read and write the same table, and there is no error.

If the configured storage cannot be used, for example because MySQL cannot be reached, UltiTools does not start and your module is not loaded. For what the server owner should do, see [Running Data Storage](../server/data-storage#unavailable-backend).

Your code behaves differently in a few cases on the three storages. Read [Storage Backend Differences](./data/backends) before you release.

## Data Snapshots {#data-snapshots}

UltiTools saves a copy of SQLite and JSON data every day, and also before a module or plugin is updated. You write no code for this. But [every release needs a new version number](./data/upgrades#before-release), or the copy before the update is not made. For where the copies are and how to restore one, see [Running Data Storage](../server/data-storage#data-snapshots).

## The Pages {#pages}

| Page | What it answers |
|---|---|
| [Entities and Columns](./data/entities) | How to write an entity class, and which types to use for money and time |
| [Reading and Writing Rows](./data/operations) | Which method to use, and how not to overwrite the changes of others |
| [Conditions and Queries](./query-dsl) | How to filter, sort, and page |
| [Unique Rows and Indexes](./data/unique-and-indexes) | How to prevent duplicate rows, and how to make queries faster |
| [Changing Tables](./data/upgrades) | What happens to old data when a new version changes the fields |
| [Storage Backend Differences](./data/backends) | What your code does differently on another storage |
| [Several Servers, One Database](./data/shared-database) | How two servers avoid doing the same work twice |
| [Transactions](../advanced/transactions) | How to make several writes succeed or fail together |
| [Running Data Storage](../server/data-storage) | How a server owner configures, backs up, and restores the data |

## Version Marks {#version-marks}

A small mark next to a heading shows the first version that has the feature. A module must write a matching `api-version` in its descriptor. An external plugin needs that version of UltiTools, or a later one, on the server.

| Mark | Lowest `api-version` for a module |
|---|---|
| <Badge type="info" text="7.8+" /> | `780` |
| <Badge type="info" text="7.9+" /> | `790` |
| <Badge type="info" text="7.10+" /> | `71000` |

Later versions follow the same pattern. For example, 7.14 is `71400` and 7.14.1 is `71401`.

## Where Old Links Went {#moved}

What used to be on this page is now on the pages above. Old links take you to the new place by themselves. If one does not, look it up here.

| Now on | Old heading |
|---|---|
| This page | [Backend Selection](#choosing-a-backend){#backend-selection .moved-anchor} |
| Entities and Columns | [Create Entity Class](./data/entities){#create-entity-class .moved-anchor}, [BaseDataEntity](./data/entities){#basedataentity .moved-anchor}, [@Table](./data/entities#table){#table .moved-anchor}, [@Column](./data/entities#column){#column .moved-anchor}, [Money Columns](./data/entities#money){#money-columns .moved-anchor}, [AuditableDataEntity](./data/entities#audit){#auditabledataentity .moved-anchor}, [User Context Management](./data/entities#audit){#user-context-management .moved-anchor}, [Utility Methods](./data/entities#audit){#utility-methods .moved-anchor}, [Stored Items](./data/entities#column-types){#stored-items .moved-anchor} |
| Reading and Writing Rows | [CRUD Operations](./data/operations){#crud-operations .moved-anchor}, [DataOperator](./data/operations){#dataoperator .moved-anchor}, [Insert](./data/operations#insert){#insert .moved-anchor}, [Choosing the ID](./data/operations#business-key-id){#business-key-id .moved-anchor}, [Insert if Absent](./data/operations#insert-if-absent){#insert-if-absent .moved-anchor}, [Query](./data/operations#read){#query .moved-anchor}, [Going Through a Whole Table](./data/operations#table-batches){#table-batches .moved-anchor}, [Update](./data/operations#update){#update .moved-anchor}, [Modify a Row Safely](./data/operations#modify){#modify .moved-anchor}, [Inside a transaction](./data/operations#modify-in-transaction){#modify-in-transaction .moved-anchor}, [Conditional Update](./data/operations#conditional-update){#conditional-update .moved-anchor}, [Numbers That Cannot Be Stored](./data/operations#non-finite-numbers){#non-finite-numbers .moved-anchor}, [Delete](./data/operations#delete){#delete .moved-anchor}, [Transactions](./data/operations#modify-in-transaction){#transactions .moved-anchor} |
| Conditions and Queries | [WhereCondition](./query-dsl#where-condition){#wherecondition .moved-anchor}, [Numbers and Enums on String Fields](./query-dsl#string-operands){#string-operands .moved-anchor}, [Comparisons](./query-dsl#comparison){#comparisons .moved-anchor}, [Null and non-finite condition values](./query-dsl#null-values){#null-and-non-finite-condition-values .moved-anchor}, [getLike](./query-dsl#getlike){#getlike .moved-anchor} |
| Unique Rows and Indexes | [@Index](./data/unique-and-indexes#index){#declared-indexes .moved-anchor}, [@Unique](./data/unique-and-indexes#unique){#unique-constraints .moved-anchor}, [Existing Rows](./data/unique-and-indexes#existing-rows){#unique-existing-rows .moved-anchor}, [Which Values Are the Same](./data/unique-and-indexes#same-values){#unique-comparison .moved-anchor}, [Limits](./data/unique-and-indexes#unique-limits){#unique-limits .moved-anchor} |
| Changing Tables | [SQL Schema Upgrades](./data/upgrades){#sql-schema-upgrades .moved-anchor}, [Existing Balance Columns](./data/upgrades#change-type){#mysql-balance .moved-anchor}, [Moving Existing Rows to Chosen IDs](./data/upgrades#moving-to-chosen-ids){#moving-to-chosen-ids .moved-anchor}, [Several Entity Classes on One Table](./data/upgrades#shared-tables){#json-shared-tables .moved-anchor}, [Notes for Developers](./data/upgrades#before-release){#data-snapshots-developers .moved-anchor} |
| Storage Backend Differences | [JSON Storage Trade-offs](./data/backends#json){#json-storage-trade-offs .moved-anchor}, [Unreadable Rows](./data/backends#unreadable-rows){#unreadable-rows .moved-anchor} |
| Several Servers, One Database | [Several Servers on One Database](./data/shared-database){#several-servers .moved-anchor}, [Server ID](./data/shared-database#server-id){#server-id .moved-anchor}, [Copied server folders](./data/shared-database#copied-server){#copied-server-folders .moved-anchor}, [Work That Only One Server May Do](./data/shared-database#claim){#work-that-only-one-server-may-do .moved-anchor}, [Crash during the work](./data/shared-database#crash){#crash-during-the-work .moved-anchor}, [No time limits on claims](./data/shared-database#no-lease){#no-time-limits-on-claims .moved-anchor} |
| Running Data Storage | [Unavailable Backend](../server/data-storage#unavailable-backend){#unavailable-backend .moved-anchor}, [Unreadable config.yml](../server/data-storage#unreadable-config){#unreadable-config .moved-anchor}, [Operating JSON Storage](../server/data-storage#json){#operating-json-storage .moved-anchor}, [Limits of snapshots](../server/data-storage#snapshot-limits){#data-snapshots-limits .moved-anchor} |
