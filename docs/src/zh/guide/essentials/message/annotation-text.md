# 注解里的文字

设置的注释、命令的说明和补全提示也可以写在[语言文件](../messages)里，跟随服务器的语言。它们是写给服主看的，或者对所有人只有一份，所以用[后备语言](../messages#language)，不跟随每个玩家。

## 引用语言文件 {#keys}

| 位置 | 写法 | 外部插件 |
|---|---|---|
| 设置的注释 | `@ConfigEntry(comment = "{config.interval}")` | 可以 |
| 命令类的说明 | `@CmdExecutor(description = "command.mail")` | 不查键，显示原文 |
| 补全提示 | `@CmdParam(value = "text", suggest = "hint.text")`，没有同名的补全方法时 | 不显示 |

路径由小写字母、数字、`_`、`-` 组成，用 `.` 分层，最多 128 个字符。

- 先找后备语言，再找模块或插件的源语言，服主改过的文字优先。颜色会去掉。
- 找不到时，注释显示原来的 `{…}`，并有警告。说明和提示显示你写的文字。
- 说明只写一个小写单词时，可能正好和某个键相同。想显示原文，就写成完整的句子。

方法上 `@CmdMapping` 的说明不同，它跟随看帮助的人的语言，见[帮助](../cmd-executor#generated-help)。

## 修改注释的文字 {#previous-comments}

改了注释的文字以后，把旧的文字列在 `previousComments` 里：

```java
@ConfigEntry(comment = "{config.lock.timeout}",
        previousComments = {"锁等待超时"})
private int lockTimeout = 30;
```

::: warning 漏写时，旧的注释会一直留在服主的文件里
框架只替换它认得出是自己写的注释，其他的都当作服主写的，不会动。
:::

## 什么时候更新 {#updating}

成功执行 `/ul reload` 以后，补全提示和框架写的注释换成新的语言。命令类的说明要重启才更新。
