/*
 * The MIT License
 *
 * Copyright (c) 2026, CloudBees, Inc.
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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.cloudbees.hudson.plugins.folder.computed.ComputedFolder;
import hudson.model.View;
import hudson.model.ViewDescriptor;
import jenkins.branch.harness.MultiBranchImpl;
import org.htmlunit.html.DomElement;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class BaseEmptyViewTest {

    @Test
    void organizationFolderEmptyView(JenkinsRule r) throws Exception {
        assertEmptyView(r, r.jenkins.createProject(OrganizationFolder.class, "top"), OrganizationFolderEmptyView.class);
    }

    @Test
    void multiBranchProjectEmptyView(JenkinsRule r) throws Exception {
        assertEmptyView(r, r.jenkins.createProject(MultiBranchImpl.class, "top"), MultiBranchProjectEmptyView.class);
    }

    private void assertEmptyView(JenkinsRule r, ComputedFolder<?> project, Class<? extends BaseEmptyView> expectedViewClass)
            throws Exception {
        View emptyView = project.getPrimaryView();
        assertThat(emptyView, instanceOf(expectedViewClass));

        ViewDescriptor descriptor = emptyView.getDescriptor();
        assertNotNull(descriptor);
        assertFalse(descriptor.isInstantiable());

        // The New Item page relies on the view descriptor to compute the "Duplicate an existing item" autocomplete URL.
        try (JenkinsRule.WebClient wc = r.createWebClient()) {
            wc.getOptions().setJavaScriptEnabled(false);
            HtmlPage page = wc.goTo(project.getUrl() + "newJob");
            DomElement from = page.getElementById("from");
            assertThat(from, notNullValue());
            assertThat(from.getAttribute("class"), containsString("auto-complete"));
            assertThat(from.getAttribute("autoCompleteUrl"), containsString("/" + project.getUrl() + "descriptorByName/"));
        }
    }
}
