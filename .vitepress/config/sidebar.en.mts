import {DefaultTheme} from "vitepress/theme";

// `@viteplus/versions`' populateSidebar reads a `skipVersioning` field that
// `DefaultTheme.SidebarItem` does not declare. `tsc --noEmit` reports TS2353
// ("Object literal may only specify known properties") on any object literal
// carrying it inside an explicitly-typed `SidebarItem[]` array — see the
// comment on the "API Reference" entry below for the full story. This
// intersection type gives the field a home instead of leaving the mismatch
// undisclosed.
type SidebarItemExt = DefaultTheme.SidebarItem & { skipVersioning?: boolean }

const sidebarGuideEN: SidebarItemExt[] = [
    // A topic that spans several pages is one collapsed entry: link is its
    // original page, items are the others.
    {
        base: '/guide/',
        text: 'Get Started',
        items: [
            {
                text: 'Introduction',
                link: 'introduction'
            },
            {
                text: 'Quick Start',
                link: 'quick-start'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Core Capabilities',
        items: [
            {
                text: 'Commands',
                link: 'essentials/cmd-executor',
                collapsed: true,
                items: [
                    {
                        text: 'Command Arguments',
                        link: 'essentials/command/arguments'
                    },
                    {
                        text: 'Tab Completion',
                        link: 'essentials/command/completion'
                    },
                    {
                        text: 'Cooldowns, Locks and Confirmation',
                        link: 'essentials/command/guards'
                    },
                    {
                        text: 'Asynchronous Commands',
                        link: 'essentials/command/async'
                    },
                    {
                        text: 'Running Configured Commands',
                        link: 'essentials/command/configured'
                    },
                    {
                        text: 'Command Replies',
                        link: 'essentials/command/replies'
                    },
                    {
                        text: 'Command Registration',
                        link: 'essentials/command/registration'
                    }
                ]
            },
            {
                text: 'Event Listener',
                link: 'essentials/event-listener'
            },
            {
                text: 'Configuration',
                link: 'essentials/config-file',
                collapsed: true,
                items: [
                    {
                        text: 'Setting Types',
                        link: 'essentials/config/types'
                    },
                    {
                        text: 'Records',
                        link: 'essentials/config/records'
                    },
                    {
                        text: 'Changing Settings from Commands',
                        link: 'essentials/config/saving'
                    },
                    {
                        text: 'Reloading Configurations',
                        link: 'essentials/config/reloading'
                    },
                    {
                        text: 'Validation',
                        link: 'advanced/config-validation'
                    },
                    {
                        text: 'Custom Converters',
                        link: 'advanced/config-converters'
                    },
                    {
                        text: 'Feature Switches and Optional Dependencies',
                        link: 'advanced/conditional-registration'
                    },
                    {
                        text: 'Files Managed for the Server Owner',
                        link: 'essentials/config/operator-files'
                    }
                ]
            },
            {
                text: 'Data Storage',
                link: 'essentials/data-storage',
                collapsed: true,
                items: [
                    {
                        text: 'Entities and Columns',
                        link: 'essentials/data/entities'
                    },
                    {
                        text: 'Reading and Writing Rows',
                        link: 'essentials/data/operations'
                    },
                    {
                        text: 'Conditions and Queries',
                        link: 'essentials/query-dsl'
                    },
                    {
                        text: 'Unique Rows and Indexes',
                        link: 'essentials/data/unique-and-indexes'
                    },
                    {
                        text: 'Changing Tables',
                        link: 'essentials/data/upgrades'
                    },
                    {
                        text: 'Storage Backend Differences',
                        link: 'essentials/data/backends'
                    },
                    {
                        text: 'Several Servers, One Database',
                        link: 'essentials/data/shared-database'
                    },
                    {
                        text: 'When the Database Fails',
                        link: 'essentials/data/errors'
                    }
                ]
            },
            {
                text: 'Transactions',
                link: 'advanced/transactions',
                collapsed: true,
                items: [
                    {
                        text: 'Declarative Transactions',
                        link: 'advanced/declarative-transactions'
                    }
                ]
            },
            {
                text: 'Messages and Languages',
                link: 'essentials/messages',
                collapsed: true,
                items: [
                    {
                        text: 'Text Written by the Server Owner',
                        link: 'essentials/message/config-text'
                    },
                    {
                        text: 'Text in Annotations',
                        link: 'essentials/message/annotation-text'
                    }
                ]
            },
            {
                text: 'Notifications',
                link: 'essentials/notifications'
            },
            {
                text: 'Items',
                link: 'essentials/items',
                collapsed: true,
                items: [
                    {
                        text: 'Owed Items',
                        link: 'essentials/item/owed-items'
                    },
                    {
                        text: 'Storing Items',
                        link: 'essentials/item/storage'
                    },
                    {
                        text: 'Registering Recipes',
                        link: 'essentials/item/recipes'
                    }
                ]
            },
            {
                text: 'Exceptions and Refusals',
                link: 'advanced/exception-handling'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Framework Mechanisms',
        items: [
            {
                text: 'Module Main Class',
                link: 'advanced/ulti-tools-plugin'
            },
            {
                text: 'Auto Registration',
                link: 'advanced/auto-register'
            },
            {
                text: 'IoC Container',
                link: 'advanced/ioc-container',
                collapsed: true,
                items: [
                    {
                        text: 'Container Details',
                        link: 'advanced/ioc/details'
                    }
                ]
            },
            {
                text: 'Module Load Ordering',
                link: 'advanced/module-dependencies'
            },
            {
                text: 'Start-up Phases',
                link: 'advanced/startup-phases'
            },
            {
                text: 'Supported Servers and Clients',
                link: 'advanced/older-servers'
            },
            {
                text: 'One JAR for Several Minecraft Versions',
                link: 'advanced/minecraft-versions'
            },
            {
                text: 'Modules in the plugins Directory',
                link: 'advanced/modules-in-plugins'
            },
            {
                text: 'External Plugins',
                link: 'advanced/external-plugin-api',
                collapsed: true,
                items: [
                    {
                        text: 'External Plugin Reference',
                        link: 'advanced/external-plugin-reference'
                    }
                ]
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Players',
        items: [
            {
                text: 'Player Cache',
                link: 'advanced/player-cache',
                collapsed: true,
                items: [
                    {
                        text: 'Player Data',
                        link: 'advanced/player-data'
                    },
                    {
                        text: 'Cooldowns',
                        link: 'advanced/cooldowns'
                    },
                    {
                        text: 'Requests Between Players',
                        link: 'advanced/player-requests'
                    }
                ]
            },
            {
                text: 'Player Holds',
                link: 'advanced/player-holds'
            },
            {
                text: 'Player Toggles',
                link: 'advanced/player-toggles'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Runtime',
        items: [
            {
                text: 'Scheduled Methods',
                link: 'advanced/scheduled-tasks',
                collapsed: true,
                items: [
                    {
                        text: 'The Scheduler',
                        link: 'advanced/scheduling/scheduler'
                    },
                    {
                        text: 'Teleports',
                        link: 'advanced/scheduling/teleports'
                    }
                ]
            },
            {
                text: 'Selecting Players, Entities and Chunks',
                link: 'advanced/selections'
            },
            {
                text: 'Placeholders',
                link: 'advanced/placeholders'
            },
            {
                text: 'Module EventBus',
                link: 'advanced/module-eventbus'
            },
            {
                text: 'Shared Services',
                link: 'advanced/sharing-services'
            },
            {
                text: 'Answering Panel Requests',
                link: 'advanced/panel-integration',
                collapsed: true,
                items: [
                    {
                        text: 'Sensitive Commands',
                        link: 'advanced/panel/sensitive-commands'
                    },
                    {
                        text: 'Panel Reference',
                        link: 'advanced/panel/reference'
                    }
                ]
            },
            {
                text: 'Economy',
                link: 'advanced/economy'
            },
            {
                text: 'Player Link',
                link: 'advanced/player-link'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'UI System',
        items: [
            {
                text: 'Dialogs and Menus',
                link: 'advanced/ui-service',
                collapsed: true,
                items: [
                    {
                        text: 'Forms',
                        link: 'advanced/ui/forms'
                    },
                    {
                        text: 'A Series of Pages',
                        link: 'advanced/ui/pages'
                    },
                    {
                        text: 'Chest Screens',
                        link: 'advanced/ui/chest'
                    },
                    {
                        text: 'Storing Real Items',
                        link: 'advanced/ui/containers'
                    }
                ]
            },
            {
                text: 'Component Pages',
                link: 'advanced/layout-pages',
                collapsed: true,
                items: [
                    {
                        text: 'Page Layout',
                        link: 'advanced/layout-guide'
                    },
                    {
                        text: 'Components',
                        link: 'advanced/layout-components'
                    },
                    {
                        text: 'Form Layouts',
                        link: 'advanced/layout-forms'
                    },
                    {
                        text: 'Custom Components',
                        link: 'advanced/layout-custom'
                    },
                    {
                        text: 'Publishing a Component Library',
                        link: 'advanced/layout-library'
                    },
                    {
                        text: 'Images and Animation',
                        link: 'advanced/layout-images'
                    },
                    {
                        text: 'Parts and Limits',
                        link: 'advanced/layout-parts'
                    }
                ]
            },
            {
                text: 'Declarative GUI',
                link: 'advanced/declarative-gui'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Toolchain',
        items: [
            {
                text: 'Testing',
                link: 'advanced/testing',
                collapsed: true,
                items: [
                    {
                        text: 'In-Process Tests',
                        link: 'advanced/testing-in-process'
                    },
                    {
                        text: 'Real-Server Tests',
                        link: 'advanced/testing-real-server'
                    },
                    {
                        text: 'Unit Tests',
                        link: 'advanced/testing-units'
                    }
                ]
            },
            {
                text: 'UltiKits CLI',
                link: 'advanced/ultikits-cli'
            },
            {
                text: 'UltiTools Maven Plugin',
                link: 'advanced/maven-plugin'
            },
            {
                text: 'Project Guidance for Coding Agents',
                link: 'advanced/ai-agents'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Releasing',
        items: [
            {
                text: 'Publishing a Module',
                link: 'advanced/publishing'
            },
            {
                text: 'Publishing on Plugin Sites',
                link: 'advanced/plugin-sites'
            },
            {
                text: 'Module Versioning',
                link: 'advanced/module-versioning',
                collapsed: true,
                items: [
                    {
                        text: 'Binary Compatibility',
                        link: 'advanced/binary-compatibility'
                    }
                ]
            },
            {
                text: 'Migrating from UltiTools 6.x',
                link: 'advanced/upgrading-to-7',
                collapsed: true,
                items: [
                    {
                        text: 'Old and New APIs',
                        link: 'advanced/upgrading-to-7-api'
                    },
                    {
                        text: 'Upgrading Within 7.x',
                        link: 'advanced/upgrading-within-7'
                    }
                ]
            }
        ]
    },
    {
        base: '/guide/',
        text: 'For Server Owners',
        items: [
            {
                text: 'Running Data Storage',
                link: 'server/data-storage'
            },
            {
                text: 'Editing Configuration Files',
                link: 'server/configuration'
            },
            {
                text: 'Language and Text',
                link: 'server/language'
            },
            {
                text: 'Player Feature Settings',
                link: 'server/player-features'
            },
            {
                text: 'UI and Items',
                link: 'server/ui-and-items'
            },
            {
                text: 'Install, Update and Troubleshoot Modules',
                link: 'server/modules'
            },
            {
                text: 'Server Status and Reloading',
                link: 'server/status'
            },
            {
                text: 'Cloud Login',
                link: 'advanced/cloud-login'
            },
            {
                text: 'Panel Permissions and Logs',
                link: 'server/panel-access'
            },
            {
                text: 'Managing the Server From the Panel',
                link: 'server/panel-operations'
            },
            {
                text: 'Server Scheduled Tasks',
                link: 'advanced/server-schedule'
            },
            {
                text: 'Common Problems',
                link: 'server/common-problems'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Reference',
        items: [
            {
                text: 'Error Codes',
                link: 'reference/errors'
            }
        ]
    },
    // D-30: this entry is added ONLY to the latest constant (sidebarGuideEN /
    // sidebarGuideZH), never to any versioned constant (_v624 / _v620 / _v610).
    // @viteplus/versions rewrites sidebar links to a version-prefixed form
    // (e.g. /v6.2.4/api/) for versioned constants, but the Function proxy's
    // scope is only /api/ — an archived prefix is outside it. Adding this to a
    // versioned constant would send archived readers to two already-retired
    // hand-written pages with unrelated content. No `base` field: every
    // existing group's base is '/guide/', and this link must resolve to
    // /api/, not /guide/api — an absolute link bypasses `base` entirely.
    //
    // Correction to the original D-30 note (found during 02-07 planning):
    // it previously said the skip-versioning field couldn't be used here
    // because `DefaultTheme.SidebarItem`'s type definition carries no such
    // field. That's true for VitePress's own type, but the field that
    // actually matters is read by a different piece of code:
    // @viteplus/versions' populateSidebar guards on it before injecting
    // `base` (node_modules/@viteplus/versions/dist/index.js). This repo has
    // no tsconfig.json and no `tsc`/`vue-tsc` step in package.json's scripts
    // or in .github/workflows/, so esbuild strips types without checking
    // them and this field has zero build-time effect today. But `tsc
    // --noEmit` DOES error on it (TS2353, "Object literal may only specify
    // known properties") the moment it is run against this file, because
    // `sidebarGuideEN` carries an explicit array type and this object
    // literal is assigned straight into it — verified directly:
    // `npx tsc --noEmit --skipLibCheck --module esnext --moduleResolution
    // bundler --target es2022 .vitepress/config/sidebar.en.mts`.
    // `nav.en.mts` uses the same field with zero errors only because
    // `navEN` carries no type annotation at all; that is not an equivalent
    // precedent, it is a different situation that happens not to trigger
    // the check. The `SidebarItemExt` alias declared above the array (this
    // file's top) is what actually resolves the mismatch: it documents that
    // `@viteplus/versions` genuinely reads this field while keeping `tsc
    // --noEmit` clean, so a contributor who later adds a type-check step to
    // CI finds the answer written down instead of re-deriving it.
    // Concretely: for the zh locale this group would
    // otherwise get `base: '/zh/'` injected, turning the absolute link
    // `/api/` into `/zh/api/` — a path the Function proxy (scoped to
    // /api/*) does not serve, and which 404s on preview. The en (root)
    // locale's `base` argument is an empty string in populateSidebar, so
    // root was never actually affected — this group carries the field on
    // both files anyway to make the "don't version, don't prefix" intent
    // explicit rather than incidental.
    //
    // The item-level field set to '_self' below — see nav.en.mts for the
    // full argument. Sidebar items render through VPSidebarItem.vue, which
    // passes `item.target` straight through to the same VPLink component
    // nav uses, so this is the same fix for the same failure: 02-UAT.md's
    // G-02-6 only diagnosed the nav half of this; this sidebar entry was
    // silently affected too.
    {
        text: 'API Reference',
        skipVersioning: true,
        items: [
            {
                text: 'API Reference',
                link: '/api/',
                target: '_self'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Release Notes',
        items: [
            {
                text: '7.19.0 (Draft)',
                link: 'release-notes/7.19.0'
            },
            {
                text: '7.18.0',
                link: 'release-notes/7.18.0'
            },
            {
                text: '7.17.0',
                link: 'release-notes/7.17.0'
            },
            {
                text: '7.16.0',
                link: 'release-notes/7.16.0'
            },
            {
                text: '7.15.2',
                link: 'release-notes/7.15.2'
            },
            {
                text: '7.15.1',
                link: 'release-notes/7.15.1'
            },
            {
                text: '7.15.0',
                link: 'release-notes/7.15.0'
            },
            {
                text: '7.14.1',
                link: 'release-notes/7.14.1'
            },
            {
                text: '7.14.0',
                link: 'release-notes/7.14.0'
            },
            {
                text: '7.13.1',
                link: 'release-notes/7.13.1'
            },
            {
                text: '7.13.0',
                link: 'release-notes/7.13.0'
            },
            {
                text: '7.12.2',
                link: 'release-notes/7.12.2'
            },
            {
                text: '7.12.1',
                link: 'release-notes/7.12.1'
            },
            {
                text: '7.12.0',
                link: 'release-notes/7.12.0'
            },
            {
                text: '7.11.0',
                link: 'release-notes/7.11.0'
            },
            {
                text: '7.10.1',
                link: 'release-notes/7.10.1'
            },
            {
                text: '7.10.0',
                link: 'release-notes/7.10.0'
            },
            {
                text: '7.9.0',
                link: 'release-notes/7.9.0'
            },
            {
                text: '7.8.0',
                link: 'release-notes/7.8.0'
            },
            {
                text: '7.7.4',
                link: 'release-notes/7.7.4'
            },
            {
                text: '7.7.3',
                link: 'release-notes/7.7.3'
            },
            {
                text: '7.7.2',
                link: 'release-notes/7.7.2'
            },
            {
                text: '7.7.1',
                link: 'release-notes/7.7.1'
            },
            {
                text: '7.7.0',
                link: 'release-notes/7.7.0'
            },
            {
                text: '7.6.0',
                link: 'release-notes/7.6.0'
            },
            {
                text: '7.5.0',
                link: 'release-notes/7.5.0'
            },
            {
                text: '7.4.0',
                link: 'release-notes/7.4.0'
            },
            {
                text: '7.3.0',
                link: 'release-notes/7.3.0'
            },
            {
                text: '7.2.0',
                link: 'release-notes/7.2.0'
            },
            {
                text: '7.1.0',
                link: 'release-notes/7.1.0'
            },
            {
                text: '7.0.0',
                link: 'release-notes/7.0.0'
            },
            {
                text: '6.5.0',
                link: 'release-notes/6.5.0'
            },
            {
                text: '6.4.0',
                link: 'release-notes/6.4.0'
            },
            {
                text: '6.3.2',
                link: 'release-notes/6.3.2'
            },
            {
                text: '6.3.1',
                link: 'release-notes/6.3.1'
            },
            {
                text: '6.3.0',
                link: 'release-notes/6.3.0'
            }
        ]
    },
]

export { sidebarGuideEN }

// Frozen from released master b517f003aff403c9fded1c0e82554ff0a08ff41f (v6.5.0).
const sidebarGuideEN_v650: SidebarItemExt[] = [
    {
        base: '/guide/',
        text: 'Get Started',
        items: [
            {
                text: 'Introduction',
                link: 'introduction'
            },
            {
                text: 'Quick Start',
                link: 'quick-start'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Core Capabilities',
        items: [
            {
                text: 'Command Executor',
                link: 'essentials/cmd-executor'
            },
            {
                text: 'Event Listener',
                link: 'essentials/event-listener'
            },
            {
                text: 'Config File',
                link: 'essentials/config-file'
            },
            {
                text: 'Data Storage',
                link: 'essentials/data-storage'
            },
            {
                text: 'Query DSL',
                link: 'essentials/query-dsl'
            },
            {
                text: 'Internationalization',
                link: 'essentials/i18n'
            },
            {
                text: 'Exception Handling',
                link: 'advanced/exception-handling'
            },
            {
                text: 'Transactions',
                link: 'advanced/transactions'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Framework Mechanisms',
        items: [
            {
                text: 'Auto Register',
                link: 'advanced/auto-register'
            },
            {
                text: 'IOC Container',
                link: 'advanced/ioc-container'
            },
            {
                text: 'Conditional Registration',
                link: 'advanced/conditional-registration'
            },
            {
                text: 'Config Validation',
                link: 'advanced/config-validation'
            },
            {
                text: 'Config Converters',
                link: 'advanced/config-converters'
            },
            {
                text: 'Module Load Ordering',
                link: 'advanced/module-dependencies'
            },
            {
                text: 'Supporting servers below 1.21',
                link: 'advanced/older-servers'
            },
            {
                text: 'External Plugin API',
                link: 'advanced/external-plugin-api'
            },
            {
                text: 'UltiToolsPlugin Base Class',
                link: 'advanced/ulti-tools-plugin'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Runtime',
        items: [
            {
                text: 'Scheduled Tasks',
                link: 'advanced/scheduled-tasks'
            },
            {
                text: 'Player Cache',
                link: 'advanced/player-cache'
            },
            {
                text: 'Module EventBus',
                link: 'advanced/module-eventbus'
            },
            {
                text: 'Panel Integration',
                link: 'advanced/panel-integration'
            },
            {
                text: 'Economy',
                link: 'advanced/economy'
            },
            {
                text: 'Cloud Login',
                link: 'advanced/cloud-login'
            },
            {
                text: 'Player Link',
                link: 'advanced/player-link'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'UI System',
        items: [
            {
                text: 'GUI Interface',
                link: 'advanced/gui'
            },
            {
                text: 'Declarative GUI',
                link: 'advanced/declarative-gui'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Toolchain',
        items: [
            {
                text: 'UltiTools Maven Plugin',
                link: 'advanced/maven-plugin'
            },
            {
                text: 'UltiKits CLI',
                link: 'advanced/ultikits-cli'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Releasing',
        items: [
            {
                text: 'Module Versioning',
                link: 'advanced/module-versioning'
            }
        ]
    },
    // Archived API navigation pins Javadoc to the frozen release.
    {
        text: 'API Reference',
        skipVersioning: true,
        items: [
            {
                text: 'API Reference',
                link: '/api/6.5.0/index.html',
                target: '_self'
            }
        ]
    },
    {
        base: '/guide/',
        text: 'Release Notes',
        items: [
            {
                text: '6.5.0',
                link: 'release-notes/6.5.0'
            },
            {
                text: '6.4.0',
                link: 'release-notes/6.4.0'
            },
            {
                text: '6.3.2',
                link: 'release-notes/6.3.2'
            },
            {
                text: '6.3.1',
                link: 'release-notes/6.3.1'
            },
            {
                text: '6.3.0',
                link: 'release-notes/6.3.0'
            }
        ]
    },
]

export { sidebarGuideEN_v650 }
