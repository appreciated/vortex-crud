package com.github.appreciated.vortex_forge.core.ui.factories.route.tree_grid;

import com.github.appreciated.vortex_forge.core.ui.factories.route.tree_grid.component.TreeGridView;
import com.vaadin.flow.data.provider.hierarchy.TreeData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TreeGridHierarchyTest {

    record Node(Integer id, Integer parentId, String title) {
    }

    @Test
    void buildsMultiLevelTreeAndPromotesOrphansToRoot() {
        Node epic = new Node(1, null, "Epic 1");
        Node story = new Node(2, 1, "Story 1.1");
        Node subtask = new Node(3, 2, "Subtask 1.1.1");
        Node orphan = new Node(4, 999, "Orphan Task");

        TreeData<Node> tree = TreeGridView.buildTreeData(
                List.of(epic, story, subtask, orphan),
                Node::id,
                Node::parentId
        );

        assertEquals(List.of(epic, orphan), tree.getRootItems());
        assertEquals(List.of(story), tree.getChildren(epic));
        assertEquals(List.of(subtask), tree.getChildren(story));
        assertTrue(tree.getChildren(subtask).isEmpty());
    }

    @Test
    void handlesSelfReferenceAndCyclesSafelyWithoutStackOverflow() {
        Node selfRef = new Node(10, 10, "Self Ref");
        Node cycleA = new Node(20, 21, "Cycle A");
        Node cycleB = new Node(21, 20, "Cycle B");

        TreeData<Node> tree = TreeGridView.buildTreeData(
                List.of(selfRef, cycleA, cycleB),
                Node::id,
                Node::parentId
        );

        assertTrue(tree.getRootItems().contains(selfRef));
        assertEquals(3, countAll(tree, null));
    }

    private int countAll(TreeData<Node> tree, Node parent) {
        List<Node> children = tree.getChildren(parent);
        int count = children.size();
        for (Node child : children) {
            count += countAll(tree, child);
        }
        return count;
    }
}
