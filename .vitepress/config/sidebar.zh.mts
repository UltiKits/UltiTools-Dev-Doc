import {DefaultTheme} from "vitepress/theme";

// @viteplus/versions 的 populateSidebar 读取的 skipVersioning 字段并不在
// DefaultTheme.SidebarItem 的类型定义里。只要该字段出现在带显式 SidebarItem[]
// 类型标注的数组元素里，tsc --noEmit 就会报 TS2353（"Object literal may only
// specify known properties"）——完整说明见下方 "API 参考" 条目的注释。这个交
// 集类型给这个字段一个类型上的归属，而不是留一条未披露的隐性诊断。
type SidebarItemExt = DefaultTheme.SidebarItem & { skipVersioning?: boolean }

const sidebarGuideZH: SidebarItemExt[] = [
    // 拆成几页的主题写成一个可展开的条目：link 是原来的页面，items 是拆出的子页。
    {
        base: '/guide/',
        text: '开始',
        items: [
            {
                text: '简介',
                link: 'introduction'
            },
            {
                text: '快速上手',
                link: 'quick-start'
            }
        ]
    },
    {
        base: '/guide/',
        text: '核心能力',
        items: [
            {
                text: '命令',
                link: 'essentials/cmd-executor',
                collapsed: true,
                items: [
                    {
                        text: '命令参数',
                        link: 'essentials/command/arguments'
                    },
                    {
                        text: 'Tab 补全',
                        link: 'essentials/command/completion'
                    },
                    {
                        text: '冷却、锁与确认',
                        link: 'essentials/command/guards'
                    },
                    {
                        text: '异步命令',
                        link: 'essentials/command/async'
                    },
                    {
                        text: '执行配置里的命令',
                        link: 'essentials/command/configured'
                    },
                    {
                        text: '命令的回复',
                        link: 'essentials/command/replies'
                    },
                    {
                        text: '命令注册',
                        link: 'essentials/command/registration'
                    }
                ]
            },
            {
                text: '事件监听器',
                link: 'essentials/event-listener'
            },
            {
                text: '配置',
                link: 'essentials/config-file',
                collapsed: true,
                items: [
                    {
                        text: '设置的类型',
                        link: 'essentials/config/types'
                    },
                    {
                        text: '用 record 保存一组值',
                        link: 'essentials/config/records'
                    },
                    {
                        text: '用命令修改配置',
                        link: 'essentials/config/saving'
                    },
                    {
                        text: '重载配置',
                        link: 'essentials/config/reloading'
                    },
                    {
                        text: '配置校验',
                        link: 'advanced/config-validation'
                    },
                    {
                        text: '自定义配置转换器',
                        link: 'advanced/config-converters'
                    },
                    {
                        text: '功能开关与可选依赖',
                        link: 'advanced/conditional-registration'
                    },
                    {
                        text: '代管服主的文件',
                        link: 'essentials/config/operator-files'
                    }
                ]
            },
            {
                text: '数据存储',
                link: 'essentials/data-storage',
                collapsed: true,
                items: [
                    {
                        text: '实体与列',
                        link: 'essentials/data/entities'
                    },
                    {
                        text: '增删改查',
                        link: 'essentials/data/operations'
                    },
                    {
                        text: '条件与查询',
                        link: 'essentials/query-dsl'
                    },
                    {
                        text: '唯一与索引',
                        link: 'essentials/data/unique-and-indexes'
                    },
                    {
                        text: '改表结构与升级',
                        link: 'essentials/data/upgrades'
                    },
                    {
                        text: '存储后端的差异',
                        link: 'essentials/data/backends'
                    },
                    {
                        text: '多台服务器共用数据库',
                        link: 'essentials/data/shared-database'
                    },
                    {
                        text: '数据库出错时',
                        link: 'essentials/data/errors'
                    }
                ]
            },
            {
                text: '事务',
                link: 'advanced/transactions',
                collapsed: true,
                items: [
                    {
                        text: '声明式事务',
                        link: 'advanced/declarative-transactions'
                    }
                ]
            },
            {
                text: '消息与语言',
                link: 'essentials/messages',
                collapsed: true,
                items: [
                    {
                        text: '服主书写的文字',
                        link: 'essentials/message/config-text'
                    },
                    {
                        text: '注解里的文字',
                        link: 'essentials/message/annotation-text'
                    }
                ]
            },
            {
                text: '通知',
                link: 'essentials/notifications'
            },
            {
                text: '物品',
                link: 'essentials/items',
                collapsed: true,
                items: [
                    {
                        text: '补发物品',
                        link: 'essentials/item/owed-items'
                    },
                    {
                        text: '存储物品',
                        link: 'essentials/item/storage'
                    },
                    {
                        text: '注册配方',
                        link: 'essentials/item/recipes'
                    }
                ]
            },
            {
                text: '异常与拒绝',
                link: 'advanced/exception-handling'
            }
        ]
    },
    {
        base: '/guide/',
        text: '框架机制',
        items: [
            {
                text: '模块主类',
                link: 'advanced/ulti-tools-plugin'
            },
            {
                text: '自动注册',
                link: 'advanced/auto-register'
            },
            {
                text: 'IoC 容器',
                link: 'advanced/ioc-container',
                collapsed: true,
                items: [
                    {
                        text: '容器细节',
                        link: 'advanced/ioc/details'
                    }
                ]
            },
            {
                text: '模块加载顺序',
                link: 'advanced/module-dependencies'
            },
            {
                text: '启动阶段与早期钩子',
                link: 'advanced/startup-phases'
            },
            {
                text: '支持的服务端和客户端',
                link: 'advanced/older-servers'
            },
            {
                text: '一个 JAR 支持多个 Minecraft 版本',
                link: 'advanced/minecraft-versions'
            },
            {
                text: '放进 plugins 目录的模块',
                link: 'advanced/modules-in-plugins'
            },
            {
                text: '外部插件',
                link: 'advanced/external-plugin-api',
                collapsed: true,
                items: [
                    {
                        text: '外部插件参考',
                        link: 'advanced/external-plugin-reference'
                    }
                ]
            }
        ]
    },
    {
        base: '/guide/',
        text: '玩家',
        items: [
            {
                text: '玩家缓存',
                link: 'advanced/player-cache',
                collapsed: true,
                items: [
                    {
                        text: '玩家数据',
                        link: 'advanced/player-data'
                    },
                    {
                        text: '冷却',
                        link: 'advanced/cooldowns'
                    },
                    {
                        text: '玩家之间的请求',
                        link: 'advanced/player-requests'
                    }
                ]
            },
            {
                text: '背包保管',
                link: 'advanced/player-holds'
            },
            {
                text: '玩家开关',
                link: 'advanced/player-toggles'
            }
        ]
    },
    {
        base: '/guide/',
        text: '运行时',
        items: [
            {
                text: '定时方法 @Scheduled',
                link: 'advanced/scheduled-tasks',
                collapsed: true,
                items: [
                    {
                        text: '调度器',
                        link: 'advanced/scheduling/scheduler'
                    },
                    {
                        text: '传送',
                        link: 'advanced/scheduling/teleports'
                    }
                ]
            },
            {
                text: '玩家、实体与区块选择',
                link: 'advanced/selections'
            },
            {
                text: '占位符',
                link: 'advanced/placeholders'
            },
            {
                text: '模块事件总线',
                link: 'advanced/module-eventbus'
            },
            {
                text: '共享服务',
                link: 'advanced/sharing-services'
            },
            {
                text: '响应面板请求',
                link: 'advanced/panel-integration',
                collapsed: true,
                items: [
                    {
                        text: '敏感命令',
                        link: 'advanced/panel/sensitive-commands'
                    },
                    {
                        text: '面板参考',
                        link: 'advanced/panel/reference'
                    }
                ]
            },
            {
                text: '经济系统',
                link: 'advanced/economy'
            },
            {
                text: '玩家链接',
                link: 'advanced/player-link'
            }
        ]
    },
    {
        base: '/guide/',
        text: '界面系统',
        items: [
            {
                text: '对话框与菜单',
                link: 'advanced/ui-service',
                collapsed: true,
                items: [
                    {
                        text: '表单',
                        link: 'advanced/ui/forms'
                    },
                    {
                        text: '连续页面',
                        link: 'advanced/ui/pages'
                    },
                    {
                        text: '箱子界面',
                        link: 'advanced/ui/chest'
                    },
                    {
                        text: '存放真实物品',
                        link: 'advanced/ui/containers'
                    }
                ]
            },
            {
                text: '整页组件',
                link: 'advanced/layout-pages',
                collapsed: true,
                items: [
                    {
                        text: '页面排版',
                        link: 'advanced/layout-guide'
                    },
                    {
                        text: '组件',
                        link: 'advanced/layout-components'
                    },
                    {
                        text: '表单排版',
                        link: 'advanced/layout-forms'
                    },
                    {
                        text: '自定义组件',
                        link: 'advanced/layout-custom'
                    },
                    {
                        text: '发布自己的组件库',
                        link: 'advanced/layout-library'
                    },
                    {
                        text: '图片与动画',
                        link: 'advanced/layout-images'
                    },
                    {
                        text: '部件与限制',
                        link: 'advanced/layout-parts'
                    }
                ]
            },
            {
                text: '声明式界面',
                link: 'advanced/declarative-gui'
            }
        ]
    },
    {
        base: '/guide/',
        text: '工具链',
        items: [
            {
                text: '测试',
                link: 'advanced/testing',
                collapsed: true,
                items: [
                    {
                        text: '进程内测试',
                        link: 'advanced/testing-in-process'
                    },
                    {
                        text: '真服务器测试',
                        link: 'advanced/testing-real-server'
                    },
                    {
                        text: '单元测试',
                        link: 'advanced/testing-units'
                    }
                ]
            },
            {
                text: 'UltiKits CLI',
                link: 'advanced/ultikits-cli'
            },
            {
                text: 'UltiTools Maven 插件',
                link: 'advanced/maven-plugin'
            },
            {
                text: '编程助手的项目指南',
                link: 'advanced/ai-agents'
            }
        ]
    },
    {
        base: '/guide/',
        text: '发布',
        items: [
            {
                text: '发布模块',
                link: 'advanced/publishing'
            },
            {
                text: '在插件站上架',
                link: 'advanced/plugin-sites'
            },
            {
                text: '模块版本规范',
                link: 'advanced/module-versioning',
                collapsed: true,
                items: [
                    {
                        text: '二进制兼容',
                        link: 'advanced/binary-compatibility'
                    }
                ]
            },
            {
                text: 'UltiTools 6.x 迁移',
                link: 'advanced/upgrading-to-7',
                collapsed: true,
                items: [
                    {
                        text: '旧新 API 对照',
                        link: 'advanced/upgrading-to-7-api'
                    },
                    {
                        text: '7.x 内升级',
                        link: 'advanced/upgrading-within-7'
                    }
                ]
            }
        ]
    },
    {
        base: '/guide/',
        text: '给服主',
        items: [
            {
                text: '数据存储运维',
                link: 'server/data-storage'
            },
            {
                text: '修改配置文件',
                link: 'server/configuration'
            },
            {
                text: '语言与文字',
                link: 'server/language'
            },
            {
                text: '玩家功能的服主设置',
                link: 'server/player-features'
            },
            {
                text: '界面与物品运维',
                link: 'server/ui-and-items'
            },
            {
                text: '安装、更新和排查模块',
                link: 'server/modules'
            },
            {
                text: '服务器状态与重载',
                link: 'server/status'
            },
            {
                text: '云端登录',
                link: 'advanced/cloud-login'
            },
            {
                text: '面板的权限与日志',
                link: 'server/panel-access'
            },
            {
                text: '用面板管理服务器',
                link: 'server/panel-operations'
            },
            {
                text: '服务器定时任务',
                link: 'advanced/server-schedule'
            },
            {
                text: '常见问题',
                link: 'server/common-problems'
            }
        ]
    },
    {
        base: '/guide/',
        text: '参考',
        items: [
            {
                text: '错误码',
                link: 'reference/errors'
            }
        ]
    },
    // D-30：这一条只加进 latest 常量（sidebarGuideEN/ZH），不进任何版本化常量
    // （_v624/_v620/_v610）。@viteplus/versions 会把 sidebar link 重写成带版本
    // 前缀的形式（如 /v6.2.4/api/），而 Function 代理的作用域只有 /api/，归档
    // 路径不在其下；加进版本化常量会把归档读者送到两个已退役的手写页，语义与
    // 这里完全不同。不写 base 字段：既有分组的 base 全是 '/guide/'，而这条要
    // 落到 /api/ 而不是 /guide/api——绝对路径的 link 会完全绕过 base 拼接。
    //
    // 对原 D-30 注释的修正（02-07 规划期间发现）：此前那句「类型定义里没有
    // 这个跳过版本化的字段所以只能靠 latest-only 放置」判断有误。VitePress
    // 自己的类型定义里确实没有，但真正读这个字段的是另一段代码：
    // @viteplus/versions 的 populateSidebar 在注入 base 之前会先看这个字段
    // （node_modules/@viteplus/versions/dist/index.js）。本仓库没有
    // tsconfig.json，package.json 的 scripts 与 .github/workflows/ 里也没有
    // 任何 tsc/vue-tsc 步骤，所以 esbuild 转译时不做类型检查，这个字段今天
    // 没有任何构建期影响。但只要真的跑 tsc --noEmit，它就会报错（TS2353，
    // "Object literal may only specify known properties"）——因为
    // sidebarGuideZH 带着显式数组类型标注，这个对象字面量是直接赋进去的。
    // 实测命令：`npx tsc --noEmit --skipLibCheck --module esnext
    // --moduleResolution bundler --target es2022
    // .vitepress/config/sidebar.zh.mts`。nav.zh.mts 用同一个字段却零报错，
    // 只是因为 navZH 完全没有类型标注——这不是等价的先例，只是恰好没触发这
    // 条检查的另一种情况。本文件顶部声明的 SidebarItemExt 交集类型才是真正
    // 解决问题的地方：它把"@viteplus/versions 确实会读这个字段"这件事写进
    // 类型里，同时让 tsc --noEmit 保持干净，日后有人给 CI 加类型检查步骤
    // 时，答案已经写在这里，不必重新推导一遍。具体后果：中文 locale 下这个
    // 分组本会被注入 base: '/zh/'，把绝对路
    // 径 /api/ 拼成 /zh/api/——这条路径不在 Function 代理（作用域 /api/*）之
    // 下，preview 上实测 404。英文（root）locale 在 populateSidebar 里传入的
    // base 参数是空字符串，本来就不受影响；两份文件都加这个字段，是为了让
    // 「不做版本化、不加前缀」这个意图显式，而不是靠巧合成立。
    //
    // 下面这条 item 上、取值为 '_self' 的字段——完整论证见 nav.zh.mts。
    // sidebar 的渲染路径是 VPSidebarItem.vue，它把 item.target 原样透传给
    // 与 nav 相同的 VPLink 组件，因此这里修的是同一个失效：02-UAT.md 的
    // G-02-6 只诊断了 nav 那一半，这条 sidebar 入口同样被悄悄波及。
    {
        text: 'API 参考',
        skipVersioning: true,
        items: [
            {
                text: 'API 参考',
                link: '/api/',
                target: '_self'
            }
        ]
    },
    {
        base: '/guide/',
        text: '发布说明',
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

export { sidebarGuideZH }

// Frozen from released master b517f003aff403c9fded1c0e82554ff0a08ff41f (v6.5.0).
const sidebarGuideZH_v650: SidebarItemExt[] = [
    {
        base: "/guide/",
        text: '开始',
        items: [
            {
                text: '简介',
                link: 'introduction'
            },
            {
                text: '快速上手',
                link: 'quick-start'
            }
        ]
    },
    {
        base: "/guide/",
        text: '核心能力',
        items: [
            {
                text: '命令执行器',
                link: 'essentials/cmd-executor'
            },
            {
                text: '事件监听器',
                link: 'essentials/event-listener'
            },
            {
                text: '配置文件',
                link: 'essentials/config-file'
            },
            {
                text: '数据储存',
                link: 'essentials/data-storage'
            },
            {
                text: '流式查询 DSL',
                link: 'essentials/query-dsl'
            },
            {
                text: 'I18n 多语言',
                link: 'essentials/i18n'
            },
            {
                text: '异常处理',
                link: 'advanced/exception-handling'
            },
            {
                text: '事务',
                link: 'advanced/transactions'
            }
        ]
    },
    {
        base: "/guide/",
        text: '框架机制',
        items: [
            {
                text: '自动注册',
                link: 'advanced/auto-register'
            },
            {
                text: 'IOC 容器',
                link: 'advanced/ioc-container'
            },
            {
                text: '条件注册',
                link: 'advanced/conditional-registration'
            },
            {
                text: '配置校验',
                link: 'advanced/config-validation'
            },
            {
                text: '配置转换器',
                link: 'advanced/config-converters'
            },
            {
                text: '模块加载顺序',
                link: 'advanced/module-dependencies'
            },
            {
                text: '支持 1.21 以下的服务端',
                link: 'advanced/older-servers'
            },
            {
                text: '外部插件 API',
                link: 'advanced/external-plugin-api'
            },
            {
                text: 'UltiToolsPlugin 基类',
                link: 'advanced/ulti-tools-plugin'
            }
        ]
    },
    {
        base: "/guide/",
        text: '运行时',
        items: [
            {
                text: '定时任务',
                link: 'advanced/scheduled-tasks'
            },
            {
                text: '玩家缓存',
                link: 'advanced/player-cache'
            },
            {
                text: '模块事件总线',
                link: 'advanced/module-eventbus'
            },
            {
                text: '面板集成',
                link: 'advanced/panel-integration'
            },
            {
                text: '经济系统',
                link: 'advanced/economy'
            },
            {
                text: '云端登录',
                link: 'advanced/cloud-login'
            },
            {
                text: '玩家链接',
                link: 'advanced/player-link'
            }
        ]
    },
    {
        base: "/guide/",
        text: '界面系统',
        items: [
            {
                text: 'GUI 界面',
                link: 'advanced/gui'
            },
            {
                text: '声明式 GUI',
                link: 'advanced/declarative-gui'
            }
        ]
    },
    {
        base: "/guide/",
        text: '工具链',
        items: [
            {
                text: 'UltiTools Maven 插件',
                link: 'advanced/maven-plugin'
            },
            {
                text: 'UltiKits CLI',
                link: 'advanced/ultikits-cli'
            }
        ]
    },
    {
        base: "/guide/",
        text: '发布',
        items: [
            {
                text: '模块版本规范',
                link: 'advanced/module-versioning'
            }
        ]
    },
    // Archived API navigation pins Javadoc to the frozen release.
    {
        text: 'API 参考',
        skipVersioning: true,
        items: [
            {
                text: 'API 参考',
                link: '/api/6.5.0/index.html',
                target: '_self'
            }
        ]
    },
    {
        base: '/guide/',
        text: '更新说明',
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

export { sidebarGuideZH_v650 }
