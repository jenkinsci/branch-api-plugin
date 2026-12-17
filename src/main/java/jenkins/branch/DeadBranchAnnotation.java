package jenkins.branch;

import com.cloudbees.hudson.plugins.folder.computed.DefaultOrphanedItemStrategy;
import com.cloudbees.hudson.plugins.folder.computed.OrphanedItemStrategy;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Actionable;
import hudson.model.Job;
import hudson.model.Run;
import java.util.ArrayList;
import java.util.List;
import jenkins.management.Badge;
import jenkins.model.annotations.Annotation;
import jenkins.model.annotations.AnnotationFactory;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.mixin.ChangeRequestSCMHead;
import jenkins.scm.api.mixin.TagSCMHead;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * Tells users of the new job and build pages that the branch of a job no longer exists,
 * and what its {@link OrphanedItemStrategy} does with it.
 * The classic pages strike the job and build names through instead, see {@link DeadBranchIndicatorAction}.
 */
@Restricted(NoExternalUse.class)
public class DeadBranchAnnotation extends Annotation {

    private final MultiBranchProject<?, ?> owner;
    private final Branch branch;

    DeadBranchAnnotation(@NonNull Actionable object, @NonNull MultiBranchProject<?, ?> owner, @NonNull Branch branch) {
        super(object);
        this.owner = owner;
        this.branch = branch;
    }

    @NonNull
    @Override
    public String getDisplayName() {
        SCMHead head = branch.getHead();
        if (head instanceof ChangeRequestSCMHead) {
            return Messages.DeadBranchAnnotation_ChangeRequest();
        }
        if (head instanceof TagSCMHead) {
            return Messages.DeadBranchAnnotation_Tag();
        }
        return Messages.DeadBranchAnnotation_Branch();
    }

    @NonNull
    @Override
    public Badge.Severity getSeverity() {
        return Badge.Severity.INFO;
    }

    /**
     * @return what happens to the job
     */
    @NonNull
    public String getDescription() {
        List<String> sentences = new ArrayList<>();
        sentences.add(Messages.DeadBranchAnnotation_NotBuilt());
        OrphanedItemStrategy strategy = owner.getOrphanedItemStrategy();
        if (strategy instanceof DefaultOrphanedItemStrategy) {
            DefaultOrphanedItemStrategy retention = (DefaultOrphanedItemStrategy) strategy;
            if (!retention.isPruneDeadBranches()) {
                sentences.add(Messages.DeadBranchAnnotation_Kept());
            } else if (retention.getDaysToKeep() <= 0 && retention.getNumToKeep() <= 0) {
                sentences.add(Messages.DeadBranchAnnotation_DeletedOnNextScan(owner.getFullDisplayName()));
            } else {
                if (retention.getDaysToKeep() > 0) {
                    sentences.add(Messages.DeadBranchAnnotation_DeletedAfterDays(retention.getDaysToKeep()));
                }
                if (retention.getNumToKeep() > 0) {
                    sentences.add(Messages.DeadBranchAnnotation_KeepsMostRecent(
                            retention.getNumToKeep(), owner.getFullDisplayName()));
                }
            }
        }
        return String.join(" ", sentences);
    }

    /**
     * @return the project that owns the job and the dead branch of the job, or {@code null} if the job's branch exists
     */
    @CheckForNull
    @SuppressWarnings({"rawtypes", "unchecked"})
    static DeadBranchAnnotation of(@NonNull Actionable object, @NonNull Job<?, ?> job) {
        if (job.getParent() instanceof MultiBranchProject) {
            MultiBranchProject p = (MultiBranchProject) job.getParent();
            BranchProjectFactory factory = p.getProjectFactory();
            if (factory.isProject(job)) {
                Branch b = factory.getBranch(factory.asProject(job));
                if (b instanceof Branch.Dead) {
                    return new DeadBranchAnnotation(object, p, b);
                }
            }
        }
        return null;
    }

    @Extension
    @SuppressWarnings("rawtypes")
    public static final class JobFactory extends AnnotationFactory<Job> {
        @Override
        public Class<Job> type() {
            return Job.class;
        }

        @NonNull
        @Override
        public List<? extends Annotation> createFor(@NonNull Job target) {
            DeadBranchAnnotation annotation = of(target, target);
            return annotation == null ? List.of() : List.of(annotation);
        }
    }

    @Extension
    @SuppressWarnings("rawtypes")
    public static final class RunFactory extends AnnotationFactory<Run> {
        @Override
        public Class<Run> type() {
            return Run.class;
        }

        @NonNull
        @Override
        public List<? extends Annotation> createFor(@NonNull Run target) {
            DeadBranchAnnotation annotation = of(target, target.getParent());
            return annotation == null ? List.of() : List.of(annotation);
        }
    }
}
