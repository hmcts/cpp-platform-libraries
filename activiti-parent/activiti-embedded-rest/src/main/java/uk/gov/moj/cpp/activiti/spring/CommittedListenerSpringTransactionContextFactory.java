package uk.gov.moj.cpp.activiti.spring;

import org.activiti.engine.impl.cfg.TransactionContext;
import org.activiti.engine.impl.cfg.TransactionContextFactory;
import org.activiti.engine.impl.interceptor.CommandContext;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Opens a {@link CommittedListenerSpringTransactionContext} for each engine command.
 */
public class CommittedListenerSpringTransactionContextFactory implements TransactionContextFactory {

    private final PlatformTransactionManager transactionManager;
    private final Integer transactionSynchronizationAdapterOrder;

    public CommittedListenerSpringTransactionContextFactory(final PlatformTransactionManager transactionManager,
                                                            final Integer transactionSynchronizationAdapterOrder) {
        this.transactionManager = transactionManager;
        this.transactionSynchronizationAdapterOrder = transactionSynchronizationAdapterOrder;
    }

    @Override
    public TransactionContext openTransactionContext(final CommandContext commandContext) {
        return new CommittedListenerSpringTransactionContext(transactionManager, commandContext, transactionSynchronizationAdapterOrder);
    }
}
