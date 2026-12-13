/*
 * The MIT License
 *
 * Copyright 2016 CloudBees, Inc.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package jenkins.branch;

import com.cloudbees.hudson.plugins.folder.Folder;
import hudson.FilePath;
import hudson.Functions;
import hudson.model.FreeStyleProject;
import hudson.model.Items;
import hudson.scm.NullSCM;
import hudson.slaves.DumbSlave;
import hudson.slaves.WorkspaceList;
import jenkins.branch.harness.MultiBranchImpl;
import jenkins.scm.impl.SingleSCMSource;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.LogRecorder;
import org.jvnet.hudson.test.junit.jupiter.BuildWatcherExtension;
import org.jvnet.hudson.test.junit.jupiter.FlagExtension;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.io.File;
import java.util.Collections;
import java.util.logging.Level;
import java.util.logging.Logger;

import static jenkins.branch.NoTriggerBranchPropertyTest.showComputation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@WithJenkins
class WorkspaceLocatorImplTest {

    private static final Logger LOGGER = Logger.getLogger(WorkspaceLocatorImplTest.class.getName());

    @SuppressWarnings("unused")
    @RegisterExtension
    private static final BuildWatcherExtension BUILD_WATCHER = new BuildWatcherExtension();

    @AutoClose
    @SuppressWarnings("unused")
    private final LogRecorder logging = new LogRecorder().record(WorkspaceLocatorImpl.class, Level.FINER);


    @TempDir
    private File tmp;

    @SuppressWarnings({"unused", "deprecation"})
    @RegisterExtension
    private final FlagExtension<Integer> pathMax = new FlagExtension<>(() -> WorkspaceLocatorImpl.PATH_MAX, v -> WorkspaceLocatorImpl.PATH_MAX = v, WorkspaceLocatorImpl.PATH_MAX_DEFAULT);

    @SuppressWarnings("unused")
    @RegisterExtension
    private final FlagExtension<WorkspaceLocatorImpl.Mode> mode = new FlagExtension<>(() -> WorkspaceLocatorImpl.MODE, v -> WorkspaceLocatorImpl.MODE = v);

    @SuppressWarnings("unused")
    @RegisterExtension
    private final FlagExtension<Boolean> preserveFolders = new FlagExtension<>(() -> WorkspaceLocatorImpl.PRESERVE_FOLDERS, v -> WorkspaceLocatorImpl.PRESERVE_FOLDERS = v);

    @SuppressWarnings("deprecation")
    @Test
    void minimize() {
        assertEquals("a_b-NX345YSMOYT4QUL4OO7V6EGKM57BBNSYVIXGXHCE4KAEVPV5KZYQ", WorkspaceLocatorImpl.minimize("a/b"));
        assertEquals("a_b_c_d-UMWYJ45JQ6FA3WXMSI3YEOLVQ5P6SFYWN26FRECRSFBUGUD27Y5A", WorkspaceLocatorImpl.minimize("a/b/c/d"));
        assertEquals("stuff_dev_flow-L5GKER67QGVMJ2UD3JCSGKEV2ACON2O4VO4RNUZ27HGUY32SYVXQ", WorkspaceLocatorImpl.minimize("stuff/dev%2Fflow"));
        assertEquals("me_longish_name_here_master-P3JSCCKIEGEC4PETCZJODHB27EFCCYGQG7TRS6WXKXZNY5INPPRQ", WorkspaceLocatorImpl.minimize("some longish name here/master"));
        assertEquals("_fit_in_a_short_path_at_all-OB76NQGNPMSKZVYU5OTRBEWQCVPKEV4APFL6JNS2FVAAW5WM5CWQ", WorkspaceLocatorImpl.minimize("really way too much to fit in a short path at all"));
        assertEquals("abc_esky_-XHOKB7XHQS32PT7KIXIDYFSRSU4SBSGHX3K5O36BMZE2CSLSOVQA", WorkspaceLocatorImpl.minimize("abc!@#$%^&*()[]{}|česky™"));
        assertEquals("lahblahblahblahblahblahblah-PKYGNQW7EX27MNOU63BZF4FUBUTNK3HIBC37PR673KBZYLRZAQLA", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblah"));
        assertEquals("ahblahblahblahblahblahblahX-B4K3CPB6GP6JRCDBAKDJNRGX42AYU55PGVSOX2UWB5SVLUW42NCA", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahX"));
        assertEquals("hblahblahblahblahblahblahXY-ZGH2VVOGO2FEM72MZYA7CWRLPBOJK2HZ4YV7IFVDLZPCNVE3CXNQ", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXY"));
        assertEquals("blahblahblahblahblahblahXYZ-I7NHG3VUEWUH3IFAPUM3HGRL7O4EFAE3FXCXPL35CWOOQSZR6S4Q", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZ"));
        assertEquals("lahblahblahblahblahblahXYZW-LRVIZHY37BWI3PKRF7WSERGRN3NGPY4T74VWKWNFRMR4IWGXJPQA", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZW"));
        assertEquals("ahblahblahblahblahblahXYZWV-KLYOGWEJODAVXII3MEM2SLNMRPE7HF6IADTBQ5MP66V3RYCL2LAA", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWV"));
        assertEquals("hblahblahblahblahblahXYZWVU-OSF24EPB4C42KAUXYHPP66XDQHOHKWPHGKZLIWREKOGZDZ46T2PQ", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWVU"));

        WorkspaceLocatorImpl.PATH_MAX = 40;
        assertEquals("a_b-NX345YSMOYT4QUL4OO7V6EGKM", WorkspaceLocatorImpl.minimize("a/b"));
        assertEquals("a_b_c_d-UMWYJ45JQ6FA3WXMSI3YEOLVQ", WorkspaceLocatorImpl.minimize("a/b/c/d"));
        assertEquals("stuff_dev_flow-L5GKER67QGVMJ2UD3JCSGKEV2", WorkspaceLocatorImpl.minimize("stuff/dev%2Fflow"));
        assertEquals("me_here_master-P3JSCCKIEGEC4PETCZJODHB27", WorkspaceLocatorImpl.minimize("some longish name here/master"));
        assertEquals("rt_path_at_all-OB76NQGNPMSKZVYU5OTRBEWQC", WorkspaceLocatorImpl.minimize("really way too much to fit in a short path at all"));
        assertEquals("abc_esky_-XHOKB7XHQS32PT7KIXIDYFSRS", WorkspaceLocatorImpl.minimize("abc!@#$%^&*()[]{}|česky™"));
        assertEquals("ahblahblahblah-PKYGNQW7EX27MNOU63BZF4FUB", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblah"));
        assertEquals("hblahblahblahX-B4K3CPB6GP6JRCDBAKDJNRGX4", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahX"));
        assertEquals("blahblahblahXY-ZGH2VVOGO2FEM72MZYA7CWRLP", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXY"));
        assertEquals("lahblahblahXYZ-I7NHG3VUEWUH3IFAPUM3HGRL7", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZ"));
        assertEquals("ahblahblahXYZW-LRVIZHY37BWI3PKRF7WSERGRN", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZW"));
        assertEquals("hblahblahXYZWV-KLYOGWEJODAVXII3MEM2SLNMR", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWV"));
        assertEquals("blahblahXYZWVU-OSF24EPB4C42KAUXYHPP66XDQ", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWVU"));

        WorkspaceLocatorImpl.PATH_MAX = 20;
        assertEquals("a_b-NX345YSMOYT4QUL", WorkspaceLocatorImpl.minimize("a/b"));
        assertEquals("_c_d-UMWYJ45JQ6FA3WX", WorkspaceLocatorImpl.minimize("a/b/c/d"));
        assertEquals("flow-L5GKER67QGVMJ2U", WorkspaceLocatorImpl.minimize("stuff/dev%2Fflow"));
        assertEquals("ster-P3JSCCKIEGEC4PE", WorkspaceLocatorImpl.minimize("some longish name here/master"));
        assertEquals("_all-OB76NQGNPMSKZVY", WorkspaceLocatorImpl.minimize("really way too much to fit in a short path at all"));
        assertEquals("sky_-XHOKB7XHQS32PT7", WorkspaceLocatorImpl.minimize("abc!@#$%^&*()[]{}|česky™"));
        assertEquals("blah-PKYGNQW7EX27MNO", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblah"));
        assertEquals("lahX-B4K3CPB6GP6JRCD", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahX"));
        assertEquals("ahXY-ZGH2VVOGO2FEM72", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXY"));
        assertEquals("hXYZ-I7NHG3VUEWUH3IF", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZ"));
        assertEquals("XYZW-LRVIZHY37BWI3PK", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZW"));
        assertEquals("YZWV-KLYOGWEJODAVXII", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWV"));
        assertEquals("ZWVU-OSF24EPB4C42KAU", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWVU"));

        WorkspaceLocatorImpl.PATH_MAX = 1;
        assertEquals("b-NX345YSMOY", WorkspaceLocatorImpl.minimize("a/b"));
        assertEquals("d-UMWYJ45JQ6", WorkspaceLocatorImpl.minimize("a/b/c/d"));
        assertEquals("w-L5GKER67QG", WorkspaceLocatorImpl.minimize("stuff/dev%2Fflow"));
        assertEquals("r-P3JSCCKIEG", WorkspaceLocatorImpl.minimize("some longish name here/master"));
        assertEquals("l-OB76NQGNPM", WorkspaceLocatorImpl.minimize("really way too much to fit in a short path at all"));
        assertEquals("_-XHOKB7XHQS", WorkspaceLocatorImpl.minimize("abc!@#$%^&*()[]{}|česky™"));
        assertEquals("h-PKYGNQW7EX", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblah"));
        assertEquals("X-B4K3CPB6GP", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahX"));
        assertEquals("Y-ZGH2VVOGO2", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXY"));
        assertEquals("Z-I7NHG3VUEW", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZ"));
        assertEquals("W-LRVIZHY37B", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZW"));
        assertEquals("V-KLYOGWEJOD", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWV"));
        assertEquals("U-OSF24EPB4C", WorkspaceLocatorImpl.minimize("blahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahblahXYZWVU"));
    }

    @Issue({"JENKINS-34564", "JENKINS-38837", "JENKINS-2111"})
    @Test
    void locate(JenkinsRule r) throws Exception {
        assertEquals("${JENKINS_HOME}/workspace/${ITEM_FULL_NAME}", r.jenkins.getRawWorkspaceDir());
        MultiBranchImpl stuff = r.createProject(MultiBranchImpl.class, "stuff");
        stuff.getSourcesList().add(new BranchSource(new SingleSCMSource("dev/flow", new NullSCM())));
        stuff.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        showComputation(stuff);
        FreeStyleProject master = r.jenkins.getItemByFullName("stuff/dev%2Fflow", FreeStyleProject.class);
        assertNotNull(master);
        assertEquals(r.jenkins.getRootPath().child("workspace/stuff_dev_flow"), r.jenkins.getWorkspaceFor(master));
        DumbSlave slave = r.createOnlineSlave();
        assertEquals(slave.getWorkspaceRoot().child("stuff_dev_flow"), slave.getWorkspaceFor(master));
        FreeStyleProject unrelated = r.createFreeStyleProject("100's of problems");
        assertEquals(r.jenkins.getRootPath().child("workspace/100's of problems"), r.jenkins.getWorkspaceFor(unrelated));
    }

    @Issue({"JENKINS-2111", "JENKINS-41068"})
    @Test
    void delete(JenkinsRule r) throws Exception {
        MultiBranchImpl p = r.createProject(MultiBranchImpl.class, "p");
        p.getSourcesList().add(new BranchSource(new SingleSCMSource("master", new NullSCM())));
        BranchSource pr1Source = new BranchSource(new SingleSCMSource("PR-1", new NullSCM()));
        p.getSourcesList().add(pr1Source);
        p.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        showComputation(p);
        FreeStyleProject master = r.jenkins.getItemByFullName("p/master", FreeStyleProject.class);
        assertNotNull(master);
        FreeStyleProject pr1 = r.jenkins.getItemByFullName("p/PR-1", FreeStyleProject.class);
        assertNotNull(pr1);
        assertEquals(r.jenkins.getRootPath().child("workspace/p_master"), r.jenkins.getWorkspaceFor(master));
        assertEquals(r.jenkins.getRootPath().child("workspace/p_PR-1"), r.jenkins.getWorkspaceFor(pr1));
        // Do builds on an agent too.
        DumbSlave slave = r.createOnlineSlave();
        assertEquals(slave.getWorkspaceRoot().child("p_master"), slave.getWorkspaceFor(master));
        assertEquals(slave.getWorkspaceRoot().child("p_PR-1"), slave.getWorkspaceFor(pr1));
        master.setAssignedNode(slave);
        assertEquals(2, r.buildAndAssertSuccess(master).getNumber());
        pr1.setAssignedNode(slave);
        assertEquals(2, r.buildAndAssertSuccess(pr1).getNumber());
        // Also make sure we are testing alternate workspaces.
        try (WorkspaceList.Lease lease = slave.toComputer().getWorkspaceList().acquire(slave.getWorkspaceFor(pr1))) {
            assertEquals(3, r.buildAndAssertSuccess(pr1).getNumber());
        }
        File pr1Root = pr1.getRootDir();
        assertTrue(pr1Root.isDirectory());
        // Now delete PR-1 and make sure its workspaces are deleted too.
        p.getSourcesList().remove(pr1Source);
        p.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        showComputation(p);
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        assertEquals(Collections.singletonList(master), r.jenkins.getAllItems(FreeStyleProject.class));
        assertEquals(Collections.singletonList(r.jenkins.getRootPath().child("workspace/p_master")), r.jenkins.getRootPath().child("workspace").listDirectories());
        assertEquals(Collections.singletonList(slave.getWorkspaceRoot().child("p_master")), slave.getWorkspaceRoot().listDirectories());
        assertFalse(pr1Root.isDirectory());
    }

    @Issue("JENKINS-2111")
    @Test
    void deleteOffline(JenkinsRule r) throws Exception {
        assumeFalse(Functions.isWindows() && System.getenv("CI") != null, "TODO observed to fail on Windows https://github.com/jenkinsci/branch-api-plugin/runs/45521728008");
        WorkspaceLocatorImpl.MODE = WorkspaceLocatorImpl.Mode.ENABLED;
        FreeStyleProject p = r.createFreeStyleProject("a'b");
        LOGGER.info("building project on agent");
        DumbSlave s = r.createSlave("remote", null, null);
        p.setAssignedNode(s);
        assertEquals(s, r.buildAndAssertSuccess(p).getBuiltOn());
        assertEquals(Collections.singletonList("a_b"), s.getWorkspaceRoot().listDirectories().stream().map(FilePath::getName).toList());
        s.getWorkspaceRoot().child(WorkspaceLocatorImpl.INDEX_FILE_NAME).copyTo(System.out);
        LOGGER.info("disconnecting agent");
        s.toComputer().disconnect(null).get();
        p.delete();
        s = (DumbSlave) r.jenkins.getNode("remote");
        LOGGER.info("reconnecting agent");
        s.toComputer().connect(true).get();
        assertEquals(Collections.emptyList(), s.getWorkspaceRoot().listDirectories());
        LOGGER.info("displaying launch log");
        s.toComputer().getLogText().writeLogTo(0, System.out);
    }

    @Issue({"JENKINS-2111", "JENKINS-58177"})
    @Test
    void uniquification(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.MODE = WorkspaceLocatorImpl.Mode.ENABLED;
        assertEquals("a_b", r.buildAndAssertSuccess(r.createFreeStyleProject("a'b")).getWorkspace().getName());
        assertEquals("a_b_2", r.buildAndAssertSuccess(r.createFreeStyleProject("a(b")).getWorkspace().getName());
        assertEquals("ch_to_fit_in_a_short_path_at_all", r.buildAndAssertSuccess(r.createFreeStyleProject("way too much to fit in a short path at all")).getWorkspace().getName());
        assertEquals("_to_fit_in_a_short_path_at_all_2", r.buildAndAssertSuccess(r.createFreeStyleProject("really way too much to fit in a short path at all")).getWorkspace().getName());
        assertEquals("_to_fit_in_a_short_path_at_all_3", r.buildAndAssertSuccess(r.createFreeStyleProject("way, way, way too much to fit in a short path at all")).getWorkspace().getName());
        assertEquals("_-__that_would_start_with_hyphen", r.buildAndAssertSuccess(r.createFreeStyleProject("mnemonic--__that_would_start_with_hyphen")).getWorkspace().getName());
        r.jenkins.getRootPath().child("workspace/" + WorkspaceLocatorImpl.INDEX_FILE_NAME).copyTo(System.out);
    }

    @Issue("JENKINS-2111")
    @Test
    void move(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.MODE = WorkspaceLocatorImpl.Mode.ENABLED;
        FreeStyleProject p = r.createFreeStyleProject("old");
        DumbSlave s = r.createSlave("remote", null, null);
        p.setAssignedNode(s);
        FilePath workspace = r.buildAndAssertSuccess(p).getWorkspace();
        assertEquals("old", workspace.getName());
        assertEquals(Collections.singletonList("old"), s.getWorkspaceRoot().listDirectories().stream().map(FilePath::getName).toList());
        workspace.child("something").write("", null);
        p.renameTo("new");
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        assertEquals(Collections.singletonList("new"), s.getWorkspaceRoot().listDirectories().stream().map(FilePath::getName).toList());
        workspace = r.buildAndAssertSuccess(p).getWorkspace();
        assertEquals("new", workspace.getName());
        assertTrue(workspace.child("something").exists());
        s.getWorkspaceRoot().child(WorkspaceLocatorImpl.INDEX_FILE_NAME).copyTo(System.out);
        // Note that we do not try to do anything for offline workspaces when a project is moved:
        // that is treated like a delete and recreate.
    }

    @Issue("JENKINS-54640")
    @Test
    void collisions(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.MODE = WorkspaceLocatorImpl.Mode.ENABLED;
        FilePath firstWs = r.buildAndAssertSuccess(r.createFreeStyleProject("first-project-with-a-rather-long-name")).getWorkspace();
        assertEquals("_project-with-a-rather-long-name", firstWs.getName());
        firstWs.deleteRecursive();
        assertEquals("roject-with-a-rather-long-name_2", r.buildAndAssertSuccess(r.createFreeStyleProject("second-project-with-a-rather-long-name")).getWorkspace().getName());
    }

    @Issue("JENKINS-76178")
    @Test
    void folderPrefixOf() {
        assertNull(WorkspaceLocatorImpl.folderPrefixOf("top-level"));
        assertEquals("repo", WorkspaceLocatorImpl.folderPrefixOf("repo/main"));
        assertEquals("a-team/sub-team/my-repo", WorkspaceLocatorImpl.folderPrefixOf("a-team/sub-team/my-repo/feature%2F123"));
        assertEquals("My Team/my-repo", WorkspaceLocatorImpl.folderPrefixOf("My Team/my-repo/main"));
        assertEquals("org/group_subgroup", WorkspaceLocatorImpl.folderPrefixOf("org/group%2Fsubgroup/main"));
        assertEquals("org/_", WorkspaceLocatorImpl.folderPrefixOf("org/%2E%2E/main"));
        assertEquals("_/_", WorkspaceLocatorImpl.folderPrefixOf(".././main"));
        assertEquals("workspaces.txt_", WorkspaceLocatorImpl.folderPrefixOf("workspaces.txt/main"));
        assertEquals("team/workspaces.txt", WorkspaceLocatorImpl.folderPrefixOf("team/workspaces.txt/main"));
    }

    @Issue("JENKINS-76178")
    @Test
    void preserveFoldersLocate(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = true;
        Folder team = r.createProject(Folder.class, "a-team");
        Folder sub = team.createProject(Folder.class, "sub-team");
        FreeStyleProject regular = sub.createProject(FreeStyleProject.class, "regular-job");
        MultiBranchImpl repo = sub.createProject(MultiBranchImpl.class, "my-repo");
        repo.getSourcesList().add(new BranchSource(new SingleSCMSource("feature/AGT-5467", new NullSCM())));
        repo.getSourcesList().add(new BranchSource(new SingleSCMSource("very-long-prefix-for-feature/AGT-5467-branch-name", new NullSCM())));
        repo.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        showComputation(repo);

        FreeStyleProject branch = r.jenkins.getItemByFullName("a-team/sub-team/my-repo/feature%2FAGT-5467", FreeStyleProject.class);
        assertNotNull(branch);
        FreeStyleProject longBranch = r.jenkins.getItemByFullName("a-team/sub-team/my-repo/very-long-prefix-for-feature%2FAGT-5467-branch-name", FreeStyleProject.class);
        assertNotNull(longBranch);

        // Regular job and multibranch job share the exact same team/sub-team parent folder hierarchy
        assertEquals(r.jenkins.getRootPath().child("workspace/a-team/sub-team/regular-job"), r.jenkins.getWorkspaceFor(regular));
        assertEquals(r.jenkins.getRootPath().child("workspace/a-team/sub-team/my-repo/feature_AGT-5467"), r.jenkins.getWorkspaceFor(branch));
        assertEquals(r.jenkins.getRootPath().child("workspace/a-team/sub-team/my-repo/for-feature_AGT-5467-branch-name"), r.jenkins.getWorkspaceFor(longBranch));
        assertTrue(r.jenkins.getWorkspaceFor(longBranch).getName().length() <= WorkspaceLocatorImpl.MAX_LENGTH);

        DumbSlave slave = r.createOnlineSlave();
        assertEquals(slave.getWorkspaceRoot().child("a-team/sub-team/my-repo/feature_AGT-5467"), slave.getWorkspaceFor(branch));
        assertEquals(slave.getWorkspaceRoot().child("a-team/sub-team/regular-job"), slave.getWorkspaceFor(regular));

        // Top-level multibranch still places branches under its own repo directory
        MultiBranchImpl topMb = r.createProject(MultiBranchImpl.class, "top-repo");
        topMb.getSourcesList().add(new BranchSource(new SingleSCMSource("dev/flow", new NullSCM())));
        topMb.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject topBranch = r.jenkins.getItemByFullName("top-repo/dev%2Fflow", FreeStyleProject.class);
        assertNotNull(topBranch);
        assertEquals(r.jenkins.getRootPath().child("workspace/top-repo/dev_flow"), r.jenkins.getWorkspaceFor(topBranch));

        // MODE=ENABLED also preserves parent folders for standalone jobs
        WorkspaceLocatorImpl.MODE = WorkspaceLocatorImpl.Mode.ENABLED;
        FreeStyleProject special = team.createProject(FreeStyleProject.class, "job's name");
        assertEquals(r.jenkins.getRootPath().child("workspace/a-team/job_s_name"), r.jenkins.getWorkspaceFor(special));
    }

    @Issue("JENKINS-76178")
    @Test
    void preserveFoldersUniquificationAndTeamIsolation(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = true;
        Folder teamA = r.createProject(Folder.class, "team-a");
        Folder teamB = r.createProject(Folder.class, "team-b");

        MultiBranchImpl repoA = teamA.createProject(MultiBranchImpl.class, "shared-service");
        repoA.getSourcesList().add(new BranchSource(new SingleSCMSource("feature/one", new NullSCM())));
        repoA.getSourcesList().add(new BranchSource(new SingleSCMSource("feature_one", new NullSCM())));
        repoA.scheduleBuild2(0).getFuture().get();

        MultiBranchImpl repoB = teamB.createProject(MultiBranchImpl.class, "shared-service");
        repoB.getSourcesList().add(new BranchSource(new SingleSCMSource("feature/one", new NullSCM())));
        repoB.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();

        FreeStyleProject aSlash = r.jenkins.getItemByFullName("team-a/shared-service/feature%2Fone", FreeStyleProject.class);
        FreeStyleProject aUnder = r.jenkins.getItemByFullName("team-a/shared-service/feature_one", FreeStyleProject.class);
        FreeStyleProject bSlash = r.jenkins.getItemByFullName("team-b/shared-service/feature%2Fone", FreeStyleProject.class);
        assertNotNull(aSlash);
        assertNotNull(aUnder);
        assertNotNull(bSlash);

        FilePath wsA1 = r.jenkins.getWorkspaceFor(aSlash);
        FilePath wsA2 = r.jenkins.getWorkspaceFor(aUnder);
        FilePath wsB1 = r.jenkins.getWorkspaceFor(bSlash);

        // Both colliding branches under team-a/shared-service stay inside that folder and are uniquified
        assertEquals(r.jenkins.getRootPath().child("workspace/team-a/shared-service"), wsA1.getParent());
        assertEquals(r.jenkins.getRootPath().child("workspace/team-a/shared-service"), wsA2.getParent());
        assertFalse(wsA1.equals(wsA2));
        assertTrue(wsA1.getName().equals("feature_one") || wsA2.getName().equals("feature_one"));
        assertTrue(wsA1.getName().equals("feature_one_2") || wsA2.getName().equals("feature_one_2"));

        // team-b/shared-service/feature/one gets its own un-suffixed workspace in team-b
        assertEquals(r.jenkins.getRootPath().child("workspace/team-b/shared-service/feature_one"), wsB1);
    }

    @Issue("JENKINS-76178")
    @Test
    void preserveFoldersDeleteAndPrune(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = true;
        Folder teamA = r.createProject(Folder.class, "team-a");
        FreeStyleProject siblingJob = teamA.createProject(FreeStyleProject.class, "freestyle-job");
        MultiBranchImpl repoA = teamA.createProject(MultiBranchImpl.class, "my-repo");
        BranchSource mainSrc = new BranchSource(new SingleSCMSource("main", new NullSCM()));
        BranchSource pr1Src = new BranchSource(new SingleSCMSource("PR/1", new NullSCM()));
        repoA.getSourcesList().add(mainSrc);
        repoA.getSourcesList().add(pr1Src);
        repoA.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();

        DumbSlave slave = r.createOnlineSlave();
        siblingJob.setAssignedNode(slave);
        r.buildAndAssertSuccess(siblingJob);

        FreeStyleProject main = r.jenkins.getItemByFullName("team-a/my-repo/main", FreeStyleProject.class);
        FreeStyleProject pr1 = r.jenkins.getItemByFullName("team-a/my-repo/PR%2F1", FreeStyleProject.class);
        assertNotNull(main);
        assertNotNull(pr1);
        main.setAssignedNode(slave);
        pr1.setAssignedNode(slave);
        r.buildAndAssertSuccess(main);
        r.buildAndAssertSuccess(pr1);
        try (WorkspaceList.Lease lease = slave.toComputer().getWorkspaceList().acquire(slave.getWorkspaceFor(pr1))) {
            r.buildAndAssertSuccess(pr1);
        }
        assertTrue(slave.getWorkspaceRoot().child("team-a/my-repo/PR_1").isDirectory());
        assertTrue(slave.getWorkspaceRoot().child("team-a/my-repo/PR_1@2").isDirectory());

        // Delete PR/1: removes PR_1 and PR_1@2, keeps main and repo directory
        repoA.getSourcesList().remove(pr1Src);
        repoA.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        assertFalse(slave.getWorkspaceRoot().child("team-a/my-repo/PR_1").exists());
        assertFalse(slave.getWorkspaceRoot().child("team-a/my-repo/PR_1@2").exists());
        assertTrue(slave.getWorkspaceRoot().child("team-a/my-repo/main").isDirectory());

        // Delete entire multibranch project: prunes empty my-repo, preserves team-a (still holds freestyle-job)
        repoA.delete();
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        assertFalse(slave.getWorkspaceRoot().child("team-a/my-repo").exists());
        assertTrue(slave.getWorkspaceRoot().child("team-a/freestyle-job").isDirectory());

        // Delete folder whose only workspace was a multibranch project: prunes both repo and team folder
        Folder teamB = r.createProject(Folder.class, "team-b");
        MultiBranchImpl repoB = teamB.createProject(MultiBranchImpl.class, "only-repo");
        repoB.getSourcesList().add(new BranchSource(new SingleSCMSource("main", new NullSCM())));
        repoB.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject mainB = r.jenkins.getItemByFullName("team-b/only-repo/main", FreeStyleProject.class);
        assertNotNull(mainB);
        mainB.setAssignedNode(slave);
        r.buildAndAssertSuccess(mainB);
        assertTrue(slave.getWorkspaceRoot().child("team-b/only-repo/main").isDirectory());

        teamB.delete();
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        assertFalse(slave.getWorkspaceRoot().child("team-b").exists());
    }

    @Issue("JENKINS-76178")
    @Test
    void preserveFoldersDeleteOffline(JenkinsRule r) throws Exception {
        assumeFalse(Functions.isWindows() && System.getenv("CI") != null, "TODO observed to fail on Windows https://github.com/jenkinsci/branch-api-plugin/runs/45521728008");
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = true;
        Folder team = r.createProject(Folder.class, "team-offline");
        MultiBranchImpl repo = team.createProject(MultiBranchImpl.class, "repo-offline");
        repo.getSourcesList().add(new BranchSource(new SingleSCMSource("dev/flow", new NullSCM())));
        repo.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject branch = r.jenkins.getItemByFullName("team-offline/repo-offline/dev%2Fflow", FreeStyleProject.class);
        assertNotNull(branch);

        DumbSlave s = r.createSlave("remote-nested", null, null);
        branch.setAssignedNode(s);
        assertEquals(s, r.buildAndAssertSuccess(branch).getBuiltOn());
        FilePath ws = s.getWorkspaceRoot().child("team-offline/repo-offline/dev_flow");
        assertTrue(ws.isDirectory());
        FilePath libsWs = s.getWorkspaceRoot().child("team-offline/repo-offline/dev_flow@libs");
        libsWs.mkdirs();

        s.toComputer().disconnect(null).get();
        team.delete();
        s = (DumbSlave) r.jenkins.getNode("remote-nested");
        s.toComputer().connect(true).get();
        assertEquals(Collections.emptyList(), s.getWorkspaceRoot().listDirectories());
    }

    @Issue("JENKINS-76178")
    @Test
    void preserveFoldersMoveAcrossFoldersAndRenameFolder(JenkinsRule r) throws Exception {
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = true;
        Folder teamA = r.createProject(Folder.class, "team-a");
        Folder teamB = r.createProject(Folder.class, "team-b");
        MultiBranchImpl repo = teamA.createProject(MultiBranchImpl.class, "my-repo");
        repo.getSourcesList().add(new BranchSource(new SingleSCMSource("feature/move-me", new NullSCM())));
        repo.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject branch = r.jenkins.getItemByFullName("team-a/my-repo/feature%2Fmove-me", FreeStyleProject.class);
        assertNotNull(branch);

        DumbSlave s = r.createSlave("remote-move", null, null);
        branch.setAssignedNode(s);
        FilePath ws = r.buildAndAssertSuccess(branch).getWorkspace();
        assertEquals(s.getWorkspaceRoot().child("team-a/my-repo/feature_move-me"), ws);
        ws.child("marker.txt").write("preserved", null);
        FilePath sibling = ws.withSuffix("@tmp");
        sibling.mkdirs();
        sibling.child("tmp.txt").write("sidecar", null);

        // Move multibranch project from team-a to team-b
        Items.move(repo, teamB);
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        FreeStyleProject movedBranch = r.jenkins.getItemByFullName("team-b/my-repo/feature%2Fmove-me", FreeStyleProject.class);
        assertNotNull(movedBranch);
        FilePath movedWs = s.getWorkspaceFor(movedBranch);
        assertEquals(s.getWorkspaceRoot().child("team-b/my-repo/feature_move-me"), movedWs);
        assertTrue(movedWs.child("marker.txt").exists());
        assertTrue(movedWs.withSuffix("@tmp").child("tmp.txt").exists());
        assertFalse(s.getWorkspaceRoot().child("team-a").exists());

        // Rename parent folder team-b -> team-c
        teamB.renameTo("team-c");
        WorkspaceLocatorImpl.Deleter.waitForTasksToFinish();
        FreeStyleProject renamedBranch = r.jenkins.getItemByFullName("team-c/my-repo/feature%2Fmove-me", FreeStyleProject.class);
        assertNotNull(renamedBranch);
        FilePath renamedWs = s.getWorkspaceFor(renamedBranch);
        assertEquals(s.getWorkspaceRoot().child("team-c/my-repo/feature_move-me"), renamedWs);
        assertTrue(renamedWs.child("marker.txt").exists());
        assertTrue(renamedWs.withSuffix("@tmp").child("tmp.txt").exists());
        assertFalse(s.getWorkspaceRoot().child("team-b").exists());
    }

    @Issue("JENKINS-76178")
    @Test
    void preserveFoldersBackwardsCompatibleWithExistingIndex(JenkinsRule r) throws Exception {
        // First build with default flat layout
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = false;
        Folder team = r.createProject(Folder.class, "team-compat");
        MultiBranchImpl repo = team.createProject(MultiBranchImpl.class, "my-repo");
        repo.getSourcesList().add(new BranchSource(new SingleSCMSource("old-branch", new NullSCM())));
        repo.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject oldBranch = r.jenkins.getItemByFullName("team-compat/my-repo/old-branch", FreeStyleProject.class);
        assertNotNull(oldBranch);
        FilePath oldWs = r.jenkins.getWorkspaceFor(oldBranch);
        assertEquals(r.jenkins.getRootPath().child("workspace/team-compat_my-repo_old-branch"), oldWs);

        // Enable PRESERVE_FOLDERS: already-indexed branch keeps its existing flat workspace,
        // while newly discovered branch allocates under the folder hierarchy
        WorkspaceLocatorImpl.PRESERVE_FOLDERS = true;
        assertEquals(oldWs, r.jenkins.getWorkspaceFor(oldBranch));
        repo.getSourcesList().add(new BranchSource(new SingleSCMSource("new/branch", new NullSCM())));
        repo.scheduleBuild2(0).getFuture().get();
        r.waitUntilNoActivity();
        FreeStyleProject newBranch = r.jenkins.getItemByFullName("team-compat/my-repo/new%2Fbranch", FreeStyleProject.class);
        assertNotNull(newBranch);
        assertEquals(r.jenkins.getRootPath().child("workspace/team-compat/my-repo/new_branch"), r.jenkins.getWorkspaceFor(newBranch));
    }

}
