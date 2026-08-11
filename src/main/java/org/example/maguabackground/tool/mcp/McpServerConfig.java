package org.example.maguabackground.tool.mcp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对应 mcp-servers/&lt;id&gt;/mcp.json，描述如何拉起一个 MCP 子进程。
 */
public class McpServerConfig {

    /** Server 标识，用作工具名前缀（如 filesystem__read_text_file）；不填则用所在目录名。 */
    private String name;

    /** 是否加载；默认 true，false 则跳过。 */
    private boolean enabled = true;

    /** 必填。要启动的可执行文件；相对路径相对安装根解析。 */
    private String command;

    /**
     * 传给 command 的参数列表。
     * 以 / 或 \ 开头的项视为相对安装根的路径（去掉前缀后拼接）；其余原样传递。
     */
    private List<String> args = new ArrayList<>();


    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }

    public List<String> getArgs() {
        return args;
    }

    public void setArgs(List<String> args) {
        this.args = args != null ? args : new ArrayList<>();
    }

}
