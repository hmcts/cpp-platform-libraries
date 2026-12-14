package uk.gov.moj.cpp.activiti.spring;

import static org.activiti.engine.impl.cfg.TransactionPropagation.REQUIRES_NEW;
import static org.activiti.engine.impl.cfg.TransactionState.COMMITTED;
import static org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED;

import org.activiti.engine.impl.cfg.TransactionListener;
import org.activiti.engine.impl.cfg.TransactionState;
import org.activiti.engine.impl.interceptor.CommandConfig;
import org.activiti.engine.impl.interceptor.CommandContext;
import org.activiti.spring.SpringTransactionContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Activiti's transaction context for Spring, except that a listener for the COMMITTED state runs once the transaction
 * has really committed.
 *
 * Activiti's own SpringTransactionContext runs a COMMITTED listener from Spring's afterCommit callback. When an engine
 * command joins a transaction that it did not begin, such as an event processor's container transaction, Spring calls
 * afterCommit as soon as the command finishes, while that transaction is still open. The most important COMMITTED
 * listener tells the job executor about a new job: it wakes up too early, cannot see the uncommitted job, and sleeps
 * for its full wait time, so a timer that is already due runs about 5 seconds late.
 *
 * This context runs COMMITTED listeners from afterCompletion instead. For a joined transaction, Spring hands
 * afterCompletion to the JTA transaction (see Spring's JtaTransactionManager), which calls it after the commit. For a
 * transaction that the command began itself, afterCompletion runs straight after the commit, as afterCommit did.
 * The listeners for the other transaction states are unchanged.
 */
public class CommittedListenerSpringTransactionContext extends SpringTransactionContext {

    private static final CommandConfig NEW_TRANSACTION = new CommandConfig(false, REQUIRES_NEW);

    public CommittedListenerSpringTransactionContext(final PlatformTransactionManager transactionManager,
                                                     final CommandContext commandContext,
                                                     final Integer transactionSynchronizationAdapterOrder) {
        super(transactionManager, commandContext, transactionSynchronizationAdapterOrder);
    }

    @Override
    public void addTransactionListener(final TransactionState transactionState, final TransactionListener transactionListener) {
        if (transactionState == COMMITTED) {
            TransactionSynchronizationManager.registerSynchronization(new RunListenerAfterCommit(transactionListener));
        } else {
            super.addTransactionListener(transactionState, transactionListener);
        }
    }

    private class RunListenerAfterCommit extends TransactionSynchronizationAdapter {

        private final TransactionListener transactionListener;

        RunListenerAfterCommit(final TransactionListener transactionListener) {
            this.transactionListener = transactionListener;
        }

        /**
         * Run the listener in a new engine command and transaction, as Activiti's SpringTransactionContext does from
         * afterCommit.
         */
        @Override
        public void afterCompletion(final int status) {
            if (status == STATUS_COMMITTED) {
                commandContext.getProcessEngineConfiguration()
                        .getCommandExecutor()
                        .execute(NEW_TRANSACTION, this::runListener);
            }
        }

        private Void runListener(final CommandContext listenerCommandContext) {
            transactionListener.execute(listenerCommandContext);
            return null;
        }
    }
}
