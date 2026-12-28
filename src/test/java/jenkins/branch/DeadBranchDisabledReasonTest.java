package jenkins.branch;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.cloudbees.hudson.plugins.folder.computed.DefaultOrphanedItemStrategy;
import hudson.model.FreeStyleProject;
import hudson.model.User;
import integration.harness.BasicMultiBranchProject;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import jenkins.scm.impl.mock.MockSCMController;
import jenkins.scm.impl.mock.MockSCMDiscoverBranches;
import jenkins.scm.impl.mock.MockSCMSource;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class DeadBranchDisabledReasonTest {

    private static final String CLASSIC_USER = "classic";

    private JenkinsRule r;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        r = rule;
    }

    @Test
    void disabledBannerSaysBranchNoLongerExists() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(false, "", ""));

            DomNode reasons = reasons(prj.getItem("feature").getUrl());
            assertThat(reasons, notNullValue());
            assertThat(reasons.getTextContent(), containsString("This branch no longer exists"));
            assertThat(reasons.getTextContent(), containsString("It is not built again"));
            assertThat(reasons.getTextContent(), containsString("Jenkins keeps it and its builds"));
        }
    }

    @Test
    void disabledBannerOfLiveBranchHasNoReason() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(false, "", ""));
            FreeStyleProject master = prj.getItem("master");
            master.disable();

            HtmlPage page = page(master.getUrl());
            assertThat(page.getElementById("disabled-banner"), notNullValue());
            assertThat(page.querySelector(".app-disabled-banner__reason"), nullValue());
        }
    }

    @Test
    void describesDeletionAfterDays() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(true, "7", ""));

            DomNode reasons = reasons(prj.getItem("feature").getUrl());
            assertThat(reasons.getTextContent(), containsString("more than 7 days"));
        }
    }

    @Test
    void describesRetainedNumberOfDeadBranches() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(true, "", "3"));

            DomNode reasons = reasons(prj.getItem("feature").getUrl());
            assertThat(reasons.getTextContent(), containsString("3 most recently built"));
        }
    }

    @Test
    void classicPagesKeepStrikeThroughAndNoticeSaysBranchNoLongerExists() throws Exception {
        try (MockSCMController c = MockSCMController.create()) {
            BasicMultiBranchProject prj = projectWithDeadBranch(c, new DefaultOrphanedItemStrategy(false, "", ""));
            FreeStyleProject feature = prj.getItem("feature");

            r.jenkins.setSecurityRealm(r.createDummySecurityRealm());
            User.getById(CLASSIC_USER, true)
                    .addProperty(new UserExperimentalFlagsProperty(Map.of("new-job-page.flag", "false")));
            try (JenkinsRule.WebClient wc =
                    r.createWebClient().withJavaScriptEnabled(false).login(CLASSIC_USER)) {
                HtmlPage jobPage = wc.goTo(feature.getUrl());
                assertThat(jobPage.getWebResponse().getContentAsString(), containsString("line-through"));
                DomNode notice = jobPage.querySelector(".warning");
                assertThat(notice, notNullValue());
                assertThat(notice.getTextContent(), containsString("This branch no longer exists"));
            }
            String buildPage = page(feature.getLastBuild().getUrl()).getWebResponse().getContentAsString();
            assertThat(buildPage, containsString("line-through"));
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

    private DomNode reasons(String url) throws Exception {
        return page(url).querySelector("#disabled-banner .app-disabled-banner__reason");
    }

    private HtmlPage page(String url) throws Exception {
        try (JenkinsRule.WebClient wc = r.createWebClient().withJavaScriptEnabled(false)) {
            return wc.goTo(url);
        }
    }
}
