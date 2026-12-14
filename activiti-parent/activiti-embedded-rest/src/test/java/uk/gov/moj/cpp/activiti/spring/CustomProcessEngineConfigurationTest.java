package uk.gov.moj.cpp.activiti.spring;

import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.Mockito.mock;

import org.activiti.engine.impl.interceptor.CommandContext;
import org.activiti.spring.autodeployment.DefaultAutoDeploymentStrategy;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Unit tests for the {@link CustomProcessEngineConfiguration} class.
 */
public class CustomProcessEngineConfigurationTest {

    private CustomProcessEngineConfiguration configuration = new CustomProcessEngineConfiguration();

    @Test
    public void shouldReturnCustomAUtoDeploymentStrategy() {
        assertThat(configuration.getAutoDeploymentStrategy(CustomAutoDeploymentStrategy.DEPLOYMENT_MODE), instanceOf(CustomAutoDeploymentStrategy.class));
    }

    @Test
    public void shouldReturnDefaultDeploymentStrategy() {
        assertThat(configuration.getAutoDeploymentStrategy(DefaultAutoDeploymentStrategy.DEPLOYMENT_MODE), instanceOf(DefaultAutoDeploymentStrategy.class));
    }

    @Test
    public void shouldOpenTransactionContextsThatRunCommittedListenersAfterTheCommit() {
        configuration.setTransactionManager(mock(PlatformTransactionManager.class));

        configuration.initTransactionContextFactory();

        assertThat(configuration.getTransactionContextFactory().openTransactionContext(mock(CommandContext.class)),
                instanceOf(CommittedListenerSpringTransactionContext.class));
    }
}
