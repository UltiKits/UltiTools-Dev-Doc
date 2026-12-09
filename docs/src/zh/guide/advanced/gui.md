# GUI 界面系统

UltiTools-API 7.x 的界面 API 建立在 Paper 对话框和箱子物品栏之上。[界面：意图与会话](/zh/guide/advanced/ui-service)负责显示、点击分派和会话结果；[声明式 GUI](/zh/guide/advanced/declarative-gui)用不可变组件树描述箱子界面。模块如果仍在使用 6.x 的箱子页面，请从[UltiTools 6.x 迁移](/zh/guide/advanced/upgrading-to-7#chest-and-confirmation)开始。

## 颜色

`com.ultikits.ultitools.entities.Colors` 枚举仍可用于选择按钮或装饰的玻璃板颜色。框架内置 GUI 的玻璃颜色和按钮材质保持不变。

```java
ItemStack glass = new ItemStack(Colors.CYAN.getGlassPaneMaterial());
```

用 `Colors#getGlassPaneMaterial()` 取得 Bukkit `Material`，或直接使用 `Material.CYAN_STAINED_GLASS_PANE` 这类具体常量。
