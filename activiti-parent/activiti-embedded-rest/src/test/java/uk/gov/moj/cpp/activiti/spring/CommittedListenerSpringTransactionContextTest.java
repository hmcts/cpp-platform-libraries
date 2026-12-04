package uk.gov.moj.cpp.activiti.spring;

import static jakarta.transaction.Status.STATUS_ACTIVE;
import static jakarta.transaction.Status.STATUS_COMMITTED;
import static jakarta.transaction.Status.STATUS_ROLLEDBACK;
import static org.activiti.engine.impl.cfg.TransactionPropagation.REQUIRES_NEW;
import static org.activiti.engine.impl.cfg.TransactionState.COMMITTED;
import static org.activiti.engine.impl.cfg.TransactionState.COMMITTING;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import uk.gov.moj.cpp.activiti.spring.conf.JakartaJtaTransactionManager;

import jakarta.transaction.Synchronization;
import jakarta.transaction.Transaction;
import jakarta.transaction.TransactionManager;

import org.activiti.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.activiti.engine.impl.cfg.TransactionListener;
import org.activiti.engine.impl.cfg.TransactionState;
import org.activiti.engine.impl.interceptor.Command;
import org.activiti.engine.impl.interceptor.CommandConfig;
import org.activiti.engine.impl.interceptor.CommandContext;
import org.activiti.engine.impl.interceptor.CommandExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * An engine command that joins a container transaction, as an event processor's command does, registers its
 * listeners through this context. The command's Spring transaction finishes before the container transaction commits.
 */
@ExtendWith(MockitoExtension.class)
class CommittedListenerSpringTransactionContextTest {

    @Mock
    private TransactionManager jtaTransactionManager;
    @Mock
    private Transaction containerTransaction;
    @Mock
    private CommandContext commandContext;
    @Mock
    private CommandContext listenerCommandContext;
    @Mock
    private ProcessEngineConfigurationImpl processEngineConfiguration;
    @Mock
    private CommandExecutor commandExecutor;
    @Mock
    private TransactionListener transactionListener;

    private TransactionTemplate joiningTransactionTemplate;
    private CommittedListenerSpringTransactionContext transactionContext;

    @BeforeEach
    void createContextInsideAnActiveContainerTransaction() throws Exception {
        when(jtaTransactionManager.getStatus()).thenReturn(STATUS_ACTIVE);
        when(jtaTransactionManager.getTransaction()).thenReturn(containerTransaction);
        final JakartaJtaTransactionManager springTransactionManager = new JakartaJtaTransactionManager(jtaTransactionManager);
        joiningTransactionTemplate = new TransactionTemplate(springTransactionManager);
        transactionContext = new CommittedListenerSpringTransactionContext(springTransactionManager, commandContext, null);
    }

    @Test
    void shouldNotRunACommittedListenerWhenAJoinedCommandFinishesBeforeTheContainerTransactionCommits() throws Exception {

        addListenerInAJoinedCommand(COMMITTED);

        verify(transactionListener, never()).execute(any());
    }

    @Test
    void shouldRunACommittedListenerInANewCommandOnceTheContainerTransactionHasCommitted() throws Exception {
        givenTheCommandExecutorRunsCommandsWithTheListenerCommandContext();

        addListenerInAJoinedCommand(COMMITTED);
        containerTransactionSynchronization().afterCompletion(STATUS_COMMITTED);

        verify(transactionListener).execute(listenerCommandContext);
        final ArgumentCaptor<CommandConfig> commandConfig = ArgumentCaptor.forClass(CommandConfig.class);
        verify(commandExecutor).execute(commandConfig.capture(), any());
        assertThat(commandConfig.getValue().getTransactionPropagation(), is(REQUIRES_NEW));
    }

    @Test
    void shouldNotRunACommittedListenerWhenTheContainerTransactionRollsBack() throws Exception {

        addListenerInAJoinedCommand(COMMITTED);
        containerTransactionSynchronization().afterCompletion(STATUS_ROLLEDBACK);

        verify(transactionListener, never()).execute(any());
        verify(commandExecutor, never()).execute(any(), any());
    }

    @Test
    void shouldStillRunACommittingListenerBeforeTheCommandFinishes() {
        addListenerInAJoinedCommand(COMMITTING);

        verify(transactionListener).execute(commandContext);
    }

    private void addListenerInAJoinedCommand(final TransactionState transactionState) {
        joiningTransactionTemplate.execute(status -> {
            transactionContext.addTransactionListener(transactionState, transactionListener);
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private void givenTheCommandExecutorRunsCommandsWithTheListenerCommandContext() {
        when(commandContext.getProcessEngineConfiguration()).thenReturn(processEngineConfiguration);
        when(processEngineConfiguration.getCommandExecutor()).thenReturn(commandExecutor);
        when(commandExecutor.execute(any(CommandConfig.class), any(Command.class)))
                .thenAnswer(invocation -> invocation.getArgument(1, Command.class).execute(listenerCommandContext));
    }

    private Synchronization containerTransactionSynchronization() throws Exception {
        final ArgumentCaptor<Synchronization> synchronization = ArgumentCaptor.forClass(Synchronization.class);
        verify(containerTransaction).registerSynchronization(synchronization.capture());
        return synchronization.getValue();
    }
}
