package com.example.workbench;

import co.vimagox.abanico.test.AbanicoChecks;
import co.vimagox.abanico.test.AbanicoRunner;
import org.junit.runner.RunWith;

/**
 * Every variant of every component: it builds, and breaks no accessibility rule. No pictures: each look is checked from its
 * resolved styles (the look tests), and by a person in the workbench.
 */
@RunWith(AbanicoRunner.class)
@AbanicoChecks(pictures = false)
public class WorkbenchChecksTest {
}
