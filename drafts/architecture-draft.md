# Architecture draft

## Context

I need to tidy up my Gmail account. A lot of mails are piling up and most of the time I do nothing with it, even though there are actions that should be done: planning an outing, storing documents such as concert tickets or bills, etc. A mailbox is not a database: it can be shut down anytime, there are limitations search capabilities, it can be hacked, etc.

I don't know yet all the features that I'm going to create in this application. In any event, ultimately, the goal is to have nothing left in the mailbox. Every mail should trigger a single or multiple actions: storing documents and content, adding items in a todo list, etc.

Soft deletion will be used: mails will be marked for deletion, until the user decides to actually delete them or a timeout is reached.

## Examples

- The raw content of every mail from X should be put into a PDF document. The mail is marked for deletion afterward.
- Every show of a mail from Y should be put into an agenda in a "to review" state and reviewed by the user afterward. The mail is marked for deletion afterward.

## Tools

Java, last TLS. This is the language I need to stay proficient at, and I know the tooling well.

Build tool Gradle. Perhaps less verbose than Maven. I'm not that opinionated for this one. Use a catalog file for dependencies.

Data must be encrypted. Only a master password can decrypt it.

There will be a UI. I don't know how to easily manage an agenda, the search for documents with tags, etc., without a UI. I choose a classic client / server paradigm to have the UI in a webapp.

Spring Boot for the server side, as it provides many features for security, architecture, testing, data layer, etc., out of the box.

Spring Data JPA for the data access layer, as I don't think that I'll need complicated queries.