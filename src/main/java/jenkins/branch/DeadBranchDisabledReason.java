package jenkins.branch;

import com.cloudbees.hudson.plugins.folder.computed.DefaultOrphanedItemStrategy;
import com.cloudbees.hudson.plugins.folder.computed.OrphanedItemStrategy;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Job;
import java.util.ArrayList;
import java.util.List;
import jenkins.model.DisabledReason;
import jenkins.model.DisabledReasonFactory;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.mixin.ChangeRequestSCMHead;
import jenkins.scm.api.mixin.TagSCMHead;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * Tells users, in the banner of a disabled job, that the branch of the job no longer exists,
 * and what its {@link OrphanedItemStrategy} does with it.
 * The classic pages also strike the job and build names through, see {@link DeadBranchIndicatorAction}.
 */
@Restricted(NoExternalUse.class)
public class DeadBranchDisabledReason extends DisabledReason {

    private final MultiBranchProject<?, ?> owner;
    private final Branch branch;

    DeadBranchDisabledReason(@NonNull Job<?, ?> job, @NonNull MultiBranchProject<?, ?> owner, @NonNull Branch branch) {
        super(job);
        this.owner = owner;
        this.branch = branch;
    }

    @NonNull
    @Override
    public String getDisplayName() {
        SCMHead head = branch.getHead();
        if (head instanceof ChangeRequestSCMHead) {
            return Messages.DeadBranchDisabledReason_ChangeRequest();
        }
        if (head instanceof TagSCMHead) {
            return Messages.DeadBranchDisabledReason_Tag();
        }
        return Messages.DeadBranchDisabledReason_Branch();
    }

    /**
     * @return what happens to the job
     */
    @NonNull
    public String getDescription() {
        List<String> sentences = new ArrayList<>();
        sentences.add(Messages.DeadBranchDisabledReason_NotBuilt());
        OrphanedItemStrategy strategy = owner.getOrphanedItemStrategy();
        if (strategy instanceof DefaultOrphanedItemStrategy retention) {
            if (!retention.isPruneDeadBranches()) {
                sentences.add(Messages.DeadBranchDisabledReason_Kept());
            } else if (retention.getDaysToKeep() <= 0 && retention.getNumToKeep() <= 0) {
                sentences.add(Messages.DeadBranchDisabledReason_DeletedOnNextScan(owner.getFullDisplayName()));
            } else {
                if (retention.getDaysToKeep() > 0) {
                    sentences.add(Messages.DeadBranchDisabledReason_DeletedAfterDays(retention.getDaysToKeep()));
                }
                if (retention.getNumToKeep() > 0) {
                    sentences.add(Messages.DeadBranchDisabledReason_KeepsMostRecent(
                            retention.getNumToKeep(), owner.getFullDisplayName()));
                }
            }
        }
        return String.join(" ", sentences);
    }

    @Extension
    public static final class Factory extends DisabledReasonFactory {
        @NonNull
        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public List<? extends DisabledReason> createFor(@NonNull Job<?, ?> job) {
            if (job.getParent() instanceof MultiBranchProject p) {
                BranchProjectFactory factory = p.getProjectFactory();
                if (factory.isProject(job)) {
                    Branch b = factory.getBranch(factory.asProject(job));
                    if (b instanceof Branch.Dead) {
                        return List.of(new DeadBranchDisabledReason(job, p, b));
                    }
                }
            }
            return List.of();
        }
    }
}
