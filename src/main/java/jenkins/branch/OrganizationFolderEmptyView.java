package jenkins.branch;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.ViewDescriptor;
import hudson.model.ViewGroup;

/**
 * Special view used when {@link OrganizationFolder} has no repositories.
 *
 * This view shows the UI to guide users to set up the repositories.
 */
public class OrganizationFolderEmptyView extends BaseEmptyView {
    /**
     * {@inheritDoc}
     */
    public OrganizationFolderEmptyView(ViewGroup owner) {
        super(owner);
    }

    @Extension
    public static class DescriptorImpl extends ViewDescriptor {
        @NonNull
        @Override
        public String getDisplayName() {
            return "Organization Folder Welcome view";
        }

        @Override
        public boolean isInstantiable() {
            return false;
        }
    }
}
