package jenkins.branch;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.cloudbees.hudson.plugins.folder.computed.DefaultOrphanedItemStrategy;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import integration.harness.BasicMultiBranchProject;
import jenkins.scm.impl.mock.MockSCMController;
import jenkins.scm.impl.mock.MockSCMDiscoverBranches;
import jenkins.scm.impl.mock.MockSCMSource;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class DeadBranchAnnotationTest {

    private static final String NEW_BUILD_PAGE_DEFAULT = "new-build-page.flag.defaultValue";
    private static final String NEW_JOB_PAGE_DEFAULT = "new-job-page.flag.defaultValue";

    private JenkinsRule r;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        r = rule;
    }

    @AfterEach
    void tearDown() {
        System.clearProperty(NEW_BUILD_PAGE_DEFAULT);
        System.clearProperty(NEW_JOB_PAGE_DEFAULT);
    }

    @Test
    void newJobPageMarksDeadBranch() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(false, "", ""));
            System.setProperty(NEW_JOB_PAGE_DEFAULT, "true");

            DomNode annotations = annotations(prj.getItem("feature").getUrl());
            assertThat(annotations, notNullValue());
            assertThat(annotations.getTextContent(), containsString("This branch no longer exists"));
            assertThat(annotations.getTextContent(), containsString("It is not built again"));
            assertThat(annotations.getTextContent(), containsString("Jenkins keeps it and its builds"));
            assertThat(annotations(prj.getItem("master").getUrl()), nullValue());
        }
    }

    @Test
    void newBuildPageMarksBuildOfDeadBranch() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(true, "7", ""));
            System.setProperty(NEW_BUILD_PAGE_DEFAULT, "true");

            FreeStyleBuild build = prj.getItem("feature").getLastBuild();
            DomNode annotations = annotations(build.getUrl());
            assertThat(annotations, notNullValue());
            assertThat(annotations.getTextContent(), containsString("This branch no longer exists"));
            assertThat(annotations.getTextContent(), containsString("more than 7 days"));
            assertThat(annotations(prj.getItem("master").getLastBuild().getUrl()), nullValue());
        }
    }

    @Test
    void describesRetainedNumberOfDeadBranches() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(true, "", "3"));
            System.setProperty(NEW_JOB_PAGE_DEFAULT, "true");

            DomNode annotations = annotations(prj.getItem("feature").getUrl());
            assertThat(annotations.getTextContent(), containsString("3 most recently built"));
        }
    }

    @Test
    void classicPagesKeepStrikeThrough() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(false, "", ""));
            FreeStyleProject feature = prj.getItem("feature");

            String jobPage = page(feature.getUrl()).getWebResponse().getContentAsString();
            assertThat(jobPage, containsString("line-through"));
            assertThat(jobPage, not(containsString("app-annotations")));
            String buildPage = page(feature.getLastBuild().getUrl()).getWebResponse().getContentAsString();
            assertThat(buildPage, containsString("line-through"));
            assertThat(buildPage, not(containsString("app-annotations")));
        }
    }

    private BasicMultiBranchProject projectWithDeadBranch(MockSCMController c, DefaultOrphanedItemStrategy strategy)
            throws Exception {
        c.createRepository("foo");
        c.createBranch("foo", "feature");
        BasicMultiBranchProject prj = r.jenkins.createProject(BasicMultiBranchProject.class, "foo");
        prj.setCriteria(null);
        prj.getSourcesList().add(new BranchSource(new MockSCMSource(c, "foo", new MockSCMDiscoverBranches())));
        prj.setOrphanedItemStrategy(strategy);
        prj.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        assertThat(prj.getItem("feature").getLastBuild(), notNullValue());

        c.deleteBranch("foo", "feature");
        prj.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject feature = prj.getItem("feature");
        assertThat(feature, notNullValue());
        assertThat(feature.isDisabled(), is(true));
        return prj;
    }

    private DomNode annotations(String url) throws Exception {
        return page(url).querySelector(".app-annotations");
    }

    private HtmlPage page(String url) throws Exception {
        try (JenkinsRule.WebClient wc = r.createWebClient().withJavaScriptEnabled(false)) {
            return wc.goTo(url);
        }
    }
}
