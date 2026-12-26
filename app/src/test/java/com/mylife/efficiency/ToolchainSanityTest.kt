package com.mylife.efficiency

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 阶段 0 的最小学情测试：只验证 JVM 单元测试链路可用。
 */
class ToolchainSanityTest {
    @Test
    fun jUnitPipelineWorks() {
        assertEquals(4, 2 + 2)
    }
}
