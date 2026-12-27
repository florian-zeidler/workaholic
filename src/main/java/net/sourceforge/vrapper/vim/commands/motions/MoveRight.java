package net.sourceforge.vrapper.vim.commands.motions;

import net.sourceforge.vrapper.platform.TextContent;

public class MoveRight extends LeftRightMotion {

    public static final Motion INSTANCE = new MoveRight();

    private MoveRight() { /* NOP */ }

	@Override
	protected int destination(int offset, TextContent content, int count) {
	    int lineEnd = content.getLineInformationOfOffset(offset).getEndOffset();
		int target = offset;
		// workaholic: a surrogate pair (emoji) counts as one character
		for (int i = 0; i < count && target < lineEnd; i++) {
			target += target + 1 < lineEnd && Character.isSurrogatePair(
					content.getText(target, 1).charAt(0), content.getText(target + 1, 1).charAt(0)) ? 2 : 1;
		}
		return target;
	}

}
