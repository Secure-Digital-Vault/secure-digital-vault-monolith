ALTER TABLE `documents`
ADD CONSTRAINT `chk_documents_file_size_positive`
CHECK (`file_size` > 0);