package net.sourceforge.vrapper.vim.commands.motions;

import net.sourceforge.vrapper.platform.TextContent;

public class MoveLeft extends LeftRightMotion {

    public static final Motion INSTANCE = new MoveLeft();

    private MoveLeft() { /* NOP */ }

	@Override
	protected int destination(int offset, TextContent content, int count) {
	    int lineBegin = content.getLineInformationOfOffset(offset).getBeginOffset();
		int target = offset;
		// workaholic: a surrogate pair (emoji) counts as one character
		for (int i = 0; i < count && target > lineBegin; i++) {
			target -= target - 1 > lineBegin && Character.isSurrogatePair(
					content.getText(target - 2, 1).charAt(0), content.getText(target - 1, 1).charAt(0)) ? 2 : 1;
		}
		return target;
	}
}
