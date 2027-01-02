---
description: "按需要找到对应的界面文档：对话框、箱子界面、存放真实物品、声明式界面，或自己排版的整页界面。"
---

# GUI 界面系统

界面的内容已经分到下面几页：

| 想做什么 | 看哪一页 |
|---|---|
| 弹出确认框、选择框或提示 | [对话框与菜单](./ui-service) |
| 做图标菜单和分页列表 | [箱子界面](./ui/chest) |
| 让玩家放入和取出物品 | [存放真实物品](./ui/containers) |
| 用可以复用的组件拼出箱子界面 | [声明式界面](./declarative-gui) |
| 自己排版整个页面 | [整页组件界面](./layout-pages) |
| 把 6.x 的界面改成 7.x | [从 UltiTools 6.x 迁移](./upgrading-to-7#chest-and-confirmation) |

## 颜色

`Colors` 枚举（`com.ultikits.ultitools.entities.Colors`）有 16 种颜色。`Colors.CYAN.getGlassPaneMaterial()` 返回对应的玻璃板材质，也就是 `Material.CYAN_STAINED_GLASS_PANE`。颜色的名称见[组件](./declarative-gui#widgets)。
